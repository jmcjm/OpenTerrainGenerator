# DimensionPresetConfig.ini

The main configuration file for a DimensionPreset. Controls biome distribution, terrain shape, caves, structures, blocks, and dimension properties.

Located at `DimensionPresets/<PresetName>/DimensionPresetConfig.ini`. A [`Fallbacks.ini`](fallbacks.md) next to it can name replacements for blocks of mods that are not installed.

---

## Preset Info

Identity and metadata for the preset.

### SettingsMode

How BTE updates this config file on load.

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `WriteAll` |
| Options | `WriteAll`, `WriteWithoutComments`, `WriteDisable` |

- **WriteAll** — regenerates the file with all settings and comments
- **WriteWithoutComments** — regenerates without comment blocks
- **WriteDisable** — never modifies the file

### Author

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `Unknown` |

### DisplayName

Name shown in the world creation GUI. Defaults to the preset folder name if blank.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(folder name)* |

### RegistryName

Shortened name used in biome resource locations (e.g. `<registry_name>:biome_name`). Defaults to folder name if blank.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(folder name)* |

### Description

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `No description given` |

### MajorVersion

Increase it when new chunks no longer fit the old ones in existing worlds. BTE then overwrites the files of the installed preset with those in the preset jar and logs a warning, see [Updating](../getting-started/sharing-a-preset.md#updating).

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |

### MinorVersion

Increase it with every other update. BTE then overwrites the files of the installed preset with those in the preset jar.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |

### SelectableInWorldCreation

Whether this preset appears in the world creation GUI as a selectable world type.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

---

## Visual Settings

### WorldFog

Distance fog color. Can be overridden per biome.

| Property | Value |
|----------|-------|
| Type | `color` |
| Default | `0xC0D8FF` |
| Range | `0x000000` – `0xFFFFFF` |

---

## Biome Distribution

Controls how biomes are placed in the world.

### BiomeMode

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `Normal` |
| Options | `Normal`, `FromImage` |

- **Normal** — biomes generated using biome groups, land/ocean distribution, and temperature
- **FromImage** — biomes read from a PNG image file (see [Image Settings](#image-settings))

### UndergroundBiomePlacement

How underground biomes (`IsUndergroundBiome: true`) are placed.

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `Noise3D` |
| Options | `Noise3D`, `Climate` |

- **Noise3D** — each underground biome fills organic 3D noise regions about 100 blocks across, sized by `UndergroundRegionSize`, `UndergroundVerticalScale` and `UndergroundBiomeRarity`. Climate and depth limits of a biome thin its regions out softly.
- **Climate** — vanilla-style selection. Every underground biome is a target box over vanilla's five climate parameters (temperature, humidity, continentalness, erosion, weirdness: the `MinClimate*`/`MaxClimate*` biome settings) and over the depth below the solid surface (`MinSurfaceDepth`/`MaxSurfaceDepth`, 128 blocks = vanilla depth 1). At each position the biome whose box is nearest (sum of squared distances, as in vanilla's `Climate.ParameterList`) wins, unless "no underground biome" is at least as near: that competitor sits at depth 0 and 1 everywhere, like vanilla's surface biomes, with distance `min(d², (1 − d)²)` plus the climate distance to the range vanilla's surface biomes cover (temperature, humidity, erosion and weirdness −1..1, continentalness −1.2..1). A climate limit left open (−2..2) is therefore not the same as vanilla's full range −1..1: beyond ±1 the open side costs a biome nothing, while "no underground biome" pays the distance, so copy vanilla's full-range sides as −1..1. Regions come out hundreds to thousands of blocks wide and lens-shaped, like vanilla's cave biomes. `UndergroundBiomeRarity`, `UndergroundRegionSize`, `UndergroundVerticalScale`, `ClimateBlend` and `UndergroundBiomeStartOffset` are not used. The surface conditions (`MinSurfaceTemperature` and the rest, `RequireColdSurface`, `AllowedUndergroundBiomes`/`DisallowedUndergroundBiomes`) and `UndergroundMinY`/`UndergroundMaxY` still apply: where the nearest box belongs to a biome that fails them, there is no underground biome, and the neighbours do not grow into that space. The climate noises are vanilla's, seeded from the world; they do not follow BTE's surface biomes or terrain.

### GenerationDepth

Maximum depth for BiomeSize, RiverSize, and LandSize calculations. Each +1 roughly doubles biome size.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `10` |
| Range | `1` – `20` |

### BiomeRarityScale

Maximum biome rarity value. Raise above 100 for finer-grained control or very rare biomes.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `100` |
| Range | `1`+ |

### OldGroupRarity

Use pre-1.16 biome group rarity calculation.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### OldLandRarity

Use old land rarity system. When `false`, LandRarity works as a straight percentage.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### LandRarity

Land occurrence as a percentage. Higher = more land, less ocean.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `99` |
| Range | `0` – `100` |

### LandSize

Land mass size. 0 = largest. Must be lower than any biome group's BiomeSize.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |
| Range | `0` – `20` |

### LandFuzzy

Adds small ocean biomes at continent edges, creating more inland lakes but larger overall continents.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `5` |
| Range | `0` – `20` |

### ForceLandAtSpawn

Ensures land always generates at or near coordinates 0,0.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### OceanBiomeSize

Ocean biome size. Higher values = smaller individual ocean biomes.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `6` |
| Range | `0` – `20` |

### DefaultOceanBiome

The ocean biome of this world. Ocean takes this biome where the ocean temperature (see [WarmOceanThreshold](#warmoceanthreshold) and the following settings) is neither warm, lukewarm, cold nor frozen, and wherever the temperature biome is not set.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `Ocean` |

### DefaultWarmOceanBiome

The ocean biome used where the ocean temperature is warm (above `WarmOceanThreshold`). Set it to `DefaultOceanBiome` to disable warm oceans. The DefaultPreset uses `Warm Ocean`.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `Ocean` |

### DefaultLukewarmOceanBiome

The ocean biome used where the ocean temperature is lukewarm (between `LukewarmOceanThreshold` and `WarmOceanThreshold`). The DefaultPreset uses `Lukewarm Ocean`.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `Ocean` |

### DefaultColdOceanBiome

The ocean biome used where the ocean temperature is cold (between `FrozenOceanThreshold` and `ColdOceanThreshold`). The DefaultPreset uses `Cold Ocean`.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `Ocean` |

### DefaultFrozenOceanBiome

The ocean biome used where the ocean temperature is frozen (below `FrozenOceanThreshold`). The DefaultPreset uses `Frozen Ocean`.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `Ocean` |

### DefaultDeepOceanBiome

The deep ocean biome that is replaced by its temperature variant (the four `DefaultDeep*OceanBiome` settings below) where it generates inside a warm, lukewarm, cold or frozen ocean. This mirrors vanilla, where a deep ocean inside a cold ocean becomes a deep cold ocean. Leave empty to disable deep ocean temperature variants. The DefaultPreset uses `Deep Ocean`.

The name must be a biome of this preset other than `DefaultOceanBiome`; otherwise the variants are disabled and a warning is logged.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

### DefaultDeepWarmOceanBiome

Replaces `DefaultDeepOceanBiome` where the ocean temperature is warm. Leave empty to keep `DefaultDeepOceanBiome` there. Only applies when `DefaultWarmOceanBiome` is a different biome than `DefaultOceanBiome`. Vanilla has no deep warm ocean, so the DefaultPreset uses `Warm Ocean` here, like vanilla does.

A name that is not a biome of this preset is ignored with a warning in the log, and `DefaultDeepOceanBiome` is kept.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

### DefaultDeepLukewarmOceanBiome

Replaces `DefaultDeepOceanBiome` where the ocean temperature is lukewarm. Leave empty to keep `DefaultDeepOceanBiome` there. Only applies when `DefaultLukewarmOceanBiome` is a different biome than `DefaultOceanBiome`. The DefaultPreset uses `Deep Lukewarm Ocean`.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

### DefaultDeepColdOceanBiome

Replaces `DefaultDeepOceanBiome` where the ocean temperature is cold. Leave empty to keep `DefaultDeepOceanBiome` there. Only applies when `DefaultColdOceanBiome` is a different biome than `DefaultOceanBiome`. The DefaultPreset uses `Deep Cold Ocean`.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

### DefaultDeepFrozenOceanBiome

Replaces `DefaultDeepOceanBiome` where the ocean temperature is frozen. Leave empty to keep `DefaultDeepOceanBiome` there. Only applies when `DefaultFrozenOceanBiome` is a different biome than `DefaultOceanBiome`. The DefaultPreset uses `Deep Frozen Ocean`.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

!!! note "One ocean biome for two temperatures"
    The temperature bands are told apart by their ocean biome. If two of `DefaultWarmOceanBiome`, `DefaultLukewarmOceanBiome`, `DefaultColdOceanBiome` and `DefaultFrozenOceanBiome` name the same biome, a deep ocean in that biome takes the deep variant of the first of them that has one, in the order warm, lukewarm, frozen, cold. The other deep variant is never used, and a warning is logged.

### WarmOceanThreshold

The ocean temperature is a noise value, roughly from `-1` to `1`. Above this threshold the ocean becomes `DefaultWarmOceanBiome`. Lower values make warm oceans more common.

The four thresholds split the noise into five bands, from warm to frozen, and must keep the order `WarmOceanThreshold` ≥ `LukewarmOceanThreshold` ≥ `ColdOceanThreshold` ≥ `FrozenOceanThreshold`. Out of order, a band becomes unreachable (for example a `FrozenOceanThreshold` above `ColdOceanThreshold` leaves no room for cold oceans), and a warning is logged. The DefaultPreset uses `0.40`, `0.145`, `-0.13` and `-0.355` with `OceanBiomeSize: 4`. Over 20 seeds this gives each ocean type 0.67–1.32 times its share of a vanilla 26.4.1 world. The noise varies slowly, so a single world can still have two or three times the average of one type, or almost none: across those 20 worlds warm ocean covers 0.4–6 % of the map, against 0.2–4.2 % in vanilla.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.4` |
| Range | `-1.0` – `1.0` |

### LukewarmOceanThreshold

Ocean temperature noise above which (and up to `WarmOceanThreshold`) the ocean becomes `DefaultLukewarmOceanBiome`. Lower values make lukewarm oceans more common.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.2` |
| Range | `-1.0` – `1.0` |

### ColdOceanThreshold

Ocean temperature noise below which (and down to `FrozenOceanThreshold`) the ocean becomes `DefaultColdOceanBiome`. Higher values make cold oceans more common. Noise between `ColdOceanThreshold` and `LukewarmOceanThreshold` keeps `DefaultOceanBiome`.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `-0.2` |
| Range | `-1.0` – `1.0` |

### FrozenOceanThreshold

Ocean temperature noise below which the ocean becomes `DefaultFrozenOceanBiome`. Higher values make frozen oceans more common.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `-0.4` |
| Range | `-1.0` – `1.0` |

### OceanTemperatureOnUngroupedLand

Land that receives no biome group generates as `DefaultOceanBiome`; these are the small seas and lakes inside continents. When `true`, these areas also take the warm, lukewarm, cold or frozen ocean biome of the local ocean temperature. When `false`, they always stay `DefaultOceanBiome`. The DefaultPreset uses `true`.

A river that crosses such an area takes the `RiverBiome` of the ocean biome it was given, not that of `DefaultOceanBiome`. Leave `RiverBiome` empty in the ocean temperature biomes unless rivers should appear there.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### FrozenOcean

Freezes the ocean around cold biomes: where the coastline cuts into a cold biome, the water becomes `DefaultFrozenOceanBiome`. This comes on top of the frozen oceans that the ocean temperature noise places (`FrozenOceanThreshold`). With `false` the world has no frozen ocean: `DefaultColdOceanBiome` takes the place of `DefaultFrozenOceanBiome`.

A biome only reaches into the ocean where its biome group is placed before the coastline is final, so the size of the group has to be between `LandSize` and `LandSize` + `LandFuzzy`.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### OceanFreezingTemperature

The highest `BiomeTemperature` of a biome that freezes the ocean around it. Only used with `FrozenOcean: true`.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.15` |
| Range | `0.0` – `2.0` |

### ImprovedBiomeBorders

Decides where border biomes generate, as in OTG 1.12:

- **`false`** — only where another biome touches one of the four sides of a cell of the biome map. Borders are thinner, and open at some corners.
- **`true`** — also where another biome only touches a corner of the cell. Borders are closed at corners and take more room: 9.3 % instead of 7.8 % of a DefaultPreset world.

`BorderInBiomes`, `OnlyBorderNear` and `NotBorderNear` of the [biome config](biome-config.md#borderinbiomes) apply in both cases.

!!! warning "Existing worlds"
    Changing this setting moves biome borders in new chunks. OTG for Minecraft 1.16 and newer had no such setting up to version 0.7, and always generated as with `true`. To keep that layout in a world made with them, set `ImprovedBiomeBorders: true` before new chunks generate.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

---

## Rivers

### RiversEnabled

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### RandomRivers

`false` = rivers follow biome borders. `true` = random placement.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### RiverRarity

Higher = more rivers. Must be between 0 and GenerationDepth.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `4` |
| Range | `0` – `20` |

### RiverSize

Higher = wider rivers.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |
| Range | `0` – `20` |

---

## Image Settings

Used when `BiomeMode: FromImage`. The biome layout is read from a picture in the preset folder: the colour of a pixel names the biome whose `BiomeMapColor` it equals.

- **Scale.** One pixel is one biome cell of 4×4 blocks, as in OTG 1.12 and 1.16. A 1000×1000 picture covers 4000×4000 blocks. The edges between two colours are roughened at block level by the same zoom every biome layout gets, so borders do not run in straight 4-block steps.
- **Position.** Pixel (0, 0) of the turned picture sits at cell `ImageXOffset`, `ImageZOffset`, that is at block `4 × ImageXOffset`, `4 × ImageZOffset`, and the picture extends towards positive X (east) and positive Z (south). To centre a picture of width `w` and height `h` on block 0, 0 use `ImageXOffset: -w/2` and `ImageZOffset: -h/2`.
- **Colours.** Only red, green and blue count; alpha is ignored. Two biomes must not share a `BiomeMapColor`. A pixel whose colour no biome has is a gap: `ImageFillBiome` in `FillEmpty`, `Repeat` and `Mirror`, random generation in `ContinueNormal`. Save the picture without anti-aliasing, or the blended colours along edges become gaps.
- **What the picture does not get.** Rivers, isle biomes and border biomes are not generated inside the picture; paint them. They are generated in the `ContinueNormal` area around it and in its gaps.
- **Terrain.** Height, volatility, `CustomHeightControl`, water level and smoothing of a column come from the biome painted there and its painted neighbours, exactly as in `BiomeMode: Normal`.
- **Memory.** The picture is decoded once per world load of the preset and kept as 2 bytes per pixel, shared by all threads: 200 MB for 10000×10000 pixels. It stays in memory until the next world load. While it is being decoded the picture itself is in memory too; how much that is depends on its format (4 bytes per pixel for 8-bit RGBA, 8 for 16-bit).
- **Missing file.** If `ImageFile` does not exist, an error is logged and the preset runs in `BiomeMode: Normal`.

### ImageFile

Picture file in the preset folder, next to `DimensionPresetConfig.ini`. PNG is the usual choice; any format Java's ImageIO reads works.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `map.png` |

### ImageMode

What is generated outside the picture.

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `Mirror` |
| Options | `Repeat`, `Mirror`, `ContinueNormal`, `FillEmpty` |

- **Repeat** — tiles the picture in every direction
- **Mirror** — tiles it, every second tile mirrored, so that the edges match
- **ContinueNormal** — generates as `BiomeMode: Normal` does (biome groups, land and ocean, isles, borders, rivers) outside the picture and in its gaps
- **FillEmpty** — fills with `ImageFillBiome`

### ImageOrientation

Which edge of the picture faces north. `North` uses the picture as it is: its top is north, its left is west. `East` turns it 90° counter-clockwise, so its right edge faces north; `South` turns it by 180°; `West` turns it 90° clockwise, so its left edge faces north. The offsets apply to the turned picture.

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `West` |
| Options | `North`, `East`, `South`, `West` |

### ImageFillBiome

Biome that surrounds the image when `ImageMode: FillEmpty`. In `FillEmpty`, `Repeat` and `Mirror` it also takes every pixel whose color no biome has. A name that is not a biome of the preset is reported as an error in the log and the fill is the default ocean (`DefaultOceanBiome`); the setting itself is left as written.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `Ocean` |

### ImageXOffset

Cell (4 blocks) on the X axis where the west edge of the turned picture starts. The same in every `ImageMode`.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |

### ImageZOffset

Cell (4 blocks) on the Z axis where the north edge of the turned picture starts. The same in every `ImageMode`.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |

---

## Terrain Height & Volatility

### WorldHeightScaleBits

Terrain height scale, as in OTG 1.12. The column height formula spans `2^value / 8 + 1` noise cells of 8 blocks, counted from block 0 (Y 0) as in OTG 1.12 and upstream, whatever the world's `MinY`; each +1 roughly doubles the height above Y 0. With `BaseHeightFraction` 0.46875 and `BiomeHeight` 0 the column centre sits at Y 123.75 with `8`, Y 63.75 with `7`, Y 33.75 with `6` and Y 18.75 with `5`, the heights OTG 1.12 gives. `8` (33 cells) is the scale of a 256-block 1.12 world; DefaultPreset and Biome Bundle use it.

Before 26.4 OTG wrote the power of two under this key. Powers of two from `32` to `512` read as their exponent: `32`, `64` and `128` as `5`, `6` and `7`, `256` as `8`, and `512` as `8` as well (a file written twice reached `512` from `8`). `9`, which this fork accepted before 26.4 but neither OTG 1.12 nor upstream did, reads as `8`.

When the key is missing, the upstream 1.20.1 key `WorldHeightScale` (the scale itself, `128` by default) is read instead, rounded down to a power of two and clamped to `32`–`256`.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `7` |
| Range | `5` – `8` |

### WorldHeightCapBits

Kept so that OTG 1.12 configs load; the generator does not use it. Old files that hold `256` or `512` read as `8`.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `8` |
| Range | `5` – `8` |

### FractureHorizontal

Horizontal terrain fracturing. Positive = more fractured coastlines and biome edges. Negative = smoother, more relaxed terrain.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.0` |
| Range | `-500.0` – `500.0` |

### FractureVertical

Vertical terrain fracturing. Positive = more cliffs, overhangs, and floating islands. Negative = spiky peaks but fewer overhangs.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.0` |
| Range | `-500.0` – `500.0` |

### ContinentalCurve

Shape of the continental height curve that `ContinentalScale` scales.

- `Linear` (default): the depth noise is shifted by `ContinentalBias`, clamped to ±1 and multiplied by the biome's `PeakFactor`/`ValleyFactor`. The curve is close to linear over the whole noise range, so the surface follows a gentle large-scale slope almost everywhere; in very flat biomes (`BiomeVolatility` at or below 0) that slope shows as 1-block contour steps every 8–12 blocks.
- `Legacy`: the OTG 1.12 curve. It saturates over large areas (about a fifth of the world gets no continental slope at all) and moves the surface mostly downwards, so flat biomes stay flat. `PeakFactor` and `ValleyFactor` become additive offsets instead of multipliers: `PeakFactor - 1` and `ValleyFactor - 1` are 1.12's `MaxAverageHeight` and `MaxAverageDepth`. `ContinentalBias` has no effect. With `ContinentalScale: 0.2` and `ContinentalHeightWeight: 0.25` (the defaults) the amplitude matches 1.12. Meant for presets ported from 1.12, such as Biome Bundle.

Switching the curve on an existing world changes the base height of new chunks by up to about 15 blocks, so new chunks next to old ones show seams.

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `Linear` |
| Values | `Linear`, `Legacy` |

### ContinentalScale

Overall amplitude of the continental height variation — the large-scale terrain undulation that biomes respond to via their `PeakFactor`/`ValleyFactor`. `0.2` is the default. Higher values make the continental highs and lows more dramatic. Setting `ContinentalScale: 0` fully disables continental undulation, giving a flat baseline (terrain shape then comes only from biome height and volatility noise).

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.2` |
| Range | `0.0` – `10.0` |

### ContinentalBias

Shifts the balance between valleys and peaks in the continental noise (`ContinentalCurve: Linear` only). Negative values produce more valleys than peaks; positive values produce more peaks than valleys. Measured splits: `-0.05` ≈ 55% valleys, `-0.15` ≈ 65% valleys, `-0.30` ≈ 77% valleys.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `-0.05` |
| Range | `-1.0` – `1.0` |

### BaseHeightFraction

Where the column centre sits when a biome's `BiomeHeight` is `0`, as a fraction of the column span set by `WorldHeightScaleBits` (`2^bits / 8 + 1` noise cells, counted from Y 0): the centre is at `8 × (2^bits / 8 + 1) × value` blocks above Y 0. With `0.46875` (the default, BTE's value) that is Y 123.75 at 8 bits and Y 63.75 at 7 bits. A value of `0` puts the centre at Y 0. Lower values sink the surface (more sky, shallower ground); higher values raise it (higher surface, deeper underground).

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.46875` |
| Range | `0.0` – `1.0` |

### BiomeHeightWeight

How much a biome's `BiomeHeight` config shifts the terrain surface. `0` puts every biome at the same baseline; higher values create more dramatic height differences between biomes.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.125` |
| Range | `0.0` – `1.0` |

### ContinentalHeightWeight

How much the continental noise shifts the terrain surface. `0` means continental noise has no effect on surface position; higher values create larger-scale terrain undulation.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.25` |
| Range | `0.0` – `1.0` |

### FalloffSteepness

Controls how sharply terrain transitions from solid to air. Higher values = thinner transition zone = sharper terrain edges. Lower values = thicker transition zone = smoother, more blobby terrain. The default `6.0` produces roughly an 80-block transition at the default biome volatility (`0.3`).

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `6.0` |
| Range | `0.1` – `100.0` |

### NoiseAmplitude

Global multiplier for the terrain noise contribution — scales the effect of every biome's `Volatility1`/`Volatility2` uniformly. `1.0` = noise at face value, higher = more chaotic terrain, `0` = falloff-only terrain (no volatility noise at all).

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` |
| Range | `0.0` – `1000.0` |

### RoughnessMaskFloor

Turns on the roughness mask and sets how rough its smooth zones are. Without the mask, terrain roughness is the same everywhere; vanilla instead has large, mostly smooth areas with rough zones in between (its `erosion` noise). Below `1.0`, a low-frequency 2D noise splits the world into smooth zones — gentle, rolling ground — and rough zones with the full hills, bumps and crests of each biome, with a soft fade between them.

The value is the roughness multiplier in the smooth zones; rough zones always use `1.0`. `0.5` = smooth zones have half the height variation, `0` = nearly flat apart from biome height and continental shape. It scales only amplitudes: the 3D terrain noise (`Volatility1`/`Volatility2`, i.e. how far the noise moves the surface from the biome's height centre, the same effect as a lower `BiomeVolatility`) and the biome `Jaggedness` term. It never changes noise frequency (`FractureHorizontal`/`FractureVertical`) or `BiomeHeight`, and the per-biome `BiomeRoughnessMask` can exempt a biome.

Smooth zones also end up somewhat lower on average: the terrain noise pushes the surface up further than it pulls it down (the density gradient is four times steeper below the height centre), and `Jaggedness` only ever lifts terrain (about `0.5 × Jaggedness × 8` blocks on average). Scaling both down therefore lowers the mean height of smooth zones a little and can add inland water. Nothing compensates for this automatically; adjust `BaseHeightFraction` or `BiomeHeight` if needed.

`1.0` turns the mask off: it is not created or sampled and terrain is exactly as without it. The mask is one cheap 2D noise sample per noise column.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` (mask off) |
| Range | `0.0` – `1.0` |

### RoughnessMaskScale

Typical width, in blocks, of the smooth and rough zones (the base period of the mask noise, which has three octaves). `1024` gives zones roughly a kilometre across; vanilla's rough and smooth areas are roughly 1-3 km across. Does nothing while `RoughnessMaskFloor` is `1.0`.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1024.0` |
| Range | `64.0` – `16384.0` |

### RoughnessMaskCoverage

Roughly the share of the world that is rough: `0.35` = about a third of the land keeps its full roughness and the rest is smooth. The value is a share of the map, not a raw noise threshold: the generator samples the mask noise on a fixed grid when the world loads and picks the threshold that gives this share. Does nothing while `RoughnessMaskFloor` is `1.0`.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.35` |
| Range | `0.0` – `1.0` |

### RoughnessMaskTransition

Share of the world taken by the soft border between smooth and rough zones, where the multiplier fades from `RoughnessMaskFloor` to `1.0` along a smoothstep curve. The border is centred on the coverage threshold: with coverage `0.35` and transition `0.3`, about 50 % of the map is fully smooth, 30 % is in between and 20 % is fully rough. Small values give sharp borders between flat and rugged land, large values a slow fade. If the border would reach past either end of the map share (for example coverage `0.05` with transition `0.5`), it is cut off there, so the actual rough share differs from `RoughnessMaskCoverage`. Does nothing while `RoughnessMaskFloor` is `1.0`.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.3` |
| Range | `0.01` – `1.0` |

### BetterSnowFall

When `false`, places a single snow layer on the highest block of every biome with a `BiomeTemperature` below `0.15`, at any height.

When `true`, as in OTG 1.12:

- **The temperature drops with height,** as Minecraft does it for rain and snow: by 0.00125 per block above Y 80. A biome with `BiomeTemperature: 0.2` has snow and ice from about Y 120.
- **The colder, the deeper:** 1 layer just below `0.15`, 8 layers below `-0.115`.
- **Snow falls through leaves:** they carry up to 3 layers, and the rest falls on the leaves or the ground below them.
- **Grass under two or more layers turns to dirt** after a while. That is a rule of Minecraft, which only spares grass under a single layer.

Biomes with `Registry(minecraft:freeze_top_layer,TOP_LAYER_MODIFICATION)`, and template biomes, get Minecraft's own snow with one layer instead. Remove that line to use this setting.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

---

## Blocks

### DefaultStoneBlock

Block used as "stone" in biomes that don't specify their own.

| Property | Value |
|----------|-------|
| Type | `block` |
| Default | `minecraft:stone` |

### WaterBlock

Block used for water level fill.

| Property | Value |
|----------|-------|
| Type | `block` |
| Default | `minecraft:water` |

### WaterLevelMax

Water fills empty space from this level downward.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `63` |

### WaterLevelMin

Water fills empty space from this level upward.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `-67` |

### IceBlock

Block used instead of water in frozen areas.

| Property | Value |
|----------|-------|
| Type | `block` |
| Default | `minecraft:ice` |

### CooledLavaBlock

Block used for cooled lava. Set to `minecraft:obsidian` for frozen lava in cold biomes.

| Property | Value |
|----------|-------|
| Type | `block` |
| Default | `minecraft:lava` |

### BedrockBlock

| Property | Value |
|----------|-------|
| Type | `block` |
| Default | `minecraft:bedrock` |

### CarverLavaBlock

Block replacing air in caves below CarverLavaBlockHeight.

| Property | Value |
|----------|-------|
| Type | `block` |
| Default | `minecraft:lava` |

### CarverLavaBlockHeight

Y level up to which cave air is replaced with CarverLavaBlock.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `10` |

### DisableBedrock

Don't generate the bottom bedrock layer.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### CeilingBedrock

Generate a ceiling bedrock layer (like the Nether).

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### FlatBedrock

Single flat bedrock layer instead of scattered.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### RemoveSurfaceStone

Place biome surface block on top of all exposed stone.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

---

## Legacy Caves & Ravines

BTE's original cave and ravine carvers. These run alongside or instead of vanilla 1.18+ noise caves depending on configuration.

### UseModernCaves

Enable the 1.18+ noise cave pipeline and aquifers. When `false`, only legacy BTE carvers are used.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### LegacyCarversEnabled

Has no effect; `CavesEnabled` and `RavinesEnabled` turn the legacy carvers off. Kept so existing configs load.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### CavesEnabled

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### EvenCaveDistribution

Use flat random distribution instead of biased-toward-bottom distribution.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### CaveRarity

Chance per chunk that a cave system starts.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `14` |
| Range | `0` – `100` |

### CaveFrequency

Cave generation attempts per chunk.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `15` |
| Range | `0` – `200` |

### CaveMinAltitude

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `8` |

### CaveMaxAltitude

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `128` |

### IndividualCaveRarity

Chance for a single cavern without an accompanying cave system.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `25` |
| Range | `0` – `100` |

### CaveSystemFrequency

Cave system start attempts per frequency cycle.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `1` |
| Range | `0` – `200` |

### CaveSystemPocketMinSize

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |
| Range | `0` – `100` |

### CaveSystemPocketMaxSize

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `3` |
| Range | `0` – `100` |

### CaveSystemPocketChance

Chance for an additional cave pocket beyond the individual cave trigger.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |
| Range | `0` – `100` |

### RavinesEnabled

Enables or disables ravines. BTE should automatically disable ravines and carvers for biomes when modded carvers are detected. The meaning depends on [UseModernCaves](#usemoderncaves):

- `UseModernCaves: false` — controls BTE's own ravines, shaped by the `Ravine*` settings below.
- `UseModernCaves: true` — controls the vanilla `minecraft:canyon` carver instead. It runs in every biome, with vanilla's seeding, so ravines start in the same chunks and follow the same paths as in a vanilla world with the same seed. The `Ravine*` settings below are not used. Template biomes that carry their own canyon carver keep it and do not get a second one.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### RavineRarity

Chance per chunk that a ravine generates.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `2` |
| Range | `0` – `100` |

### RavineMinAltitude

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `20` |

### RavineMaxAltitude

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `68` |

### RavineMinLength

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `84` |
| Range | `1` – `500` |

### RavineMaxLength

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `112` |
| Range | `1` – `500` |

### RavineDepth

Depth multiplier for ravines.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `3.0` |
| Range | `0.1` – `15.0` |

---

## Noise Caves (1.18+)

Modern noise-based cave generation. Requires `UseModernCaves: true`.

### NoiseCavesEnabled

Enable noise cave carving (cheese, spaghetti, and noodle caves).

Noise caves meet the surface the way vanilla's overworld density does. BTE's terrain density is converted to the units of vanilla's terrain density (`sloped_cheese`) by dividing it by 128: BTE's 3D terrain noise is the same legacy noise as vanilla's `base_3d_noise`, scaled 128 times larger. Where the terrain density at a block is below 1.5625, only entrance tunnels and noodle caves carve, by vanilla's `min(density, 5 × entrances)`; below that depth every cave type carves, with the cheese caves damped by `clamp(1.5 - 0.64 × density, 0, 0.5)`. The underground term (damped cheese, spaghetti and pillars) is combined at the corners of vanilla's 4×8×4 lattice, with the damping of each corner's own terrain density, and interpolated, and the noodle caves join it per block, as vanilla does, so deep underground the caves are vanilla's. Which of the two zones a block is in, and the entrance term, are decided per block from the terrain density the terrain fill interpolated: vanilla interpolates them too, which in presets whose terrain density rises much faster than vanilla's would carve the top of the terrain away (see [`NoiseCaveVanillaEvaluation`](#noisecavevanillaevaluation) to interpolate them as vanilla does). How deep the entrance-only zone reaches follows the terrain: about 1.5625 × 256 × (0.9 × `BiomeVolatility` + 0.1) / `FalloffSteepness` blocks, so about 18 blocks under DefaultPreset's plains and deeper under rough biomes. With `NoiseCaveAquifers: None`, columns under terrain water get neither entrances nor noodle caves in that zone, so they do not hole the floors of oceans, rivers and lakes; where a preset's terrain density passes 1.5625 within a block or two under the floor, the deeper caves can still open there.

The settings `NoiseCaveSurfaceSuppressionRange`, `NoiseCaveSurfaceBreakthroughChance`, `NoiseCaveSurfaceBreakthroughScale` and `NoiseCaveSurfaceEntranceGradient` were removed. They are ignored when a preset still has them.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### AquifersEnabled

Deprecated: has no effect. Noise caves are filled according to [`NoiseCaveAquifers`](#noisecaveaquifers), and `NoiseCaveAquifersEnabled` decides whether an aquifer is built at all.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### OreVeinsEnabled

Generates vanilla's large ore veins: copper ore with granite between Y 0 and 50, iron ore with tuff between Y -60 and -8, with the sizes and the frequency of vanilla. They generate with modern and with legacy caves and only replace `minecraft:stone` and `minecraft:deepslate`. [`NoiseCaveVeinsEnabled`](#noisecaveveinsenabled) has to be `true` as well, and `DisableOreGen: true` turns them off.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### NoiseCaveFinalDensityOffset

Added to final cave density. Negative = more caves, positive = fewer caves.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.0` |
| Range | `-5.0` – `5.0` |

### NoiseCaveFinalDensityScale

Final density multiplier. Values >1 = denser rock (smaller caves), <1 = larger caves.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` |
| Range | `0.1` – `5.0` |

### NoiseCaveSpaghetti2DScale

Spaghetti 2D cave thickness/strength multiplier. `0` turns 2D spaghetti caves off.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` |
| Range | `0.0` – `5.0` |

### NoiseCaveSpaghetti3DScale

Spaghetti 3D cave (entrances, rarity, thickness) multiplier. `0` turns 3D spaghetti caves and cave entrances off; the 2D spaghetti caves stay, without the 3D roughness added to them. Cheese caves do not depend on this setting.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` |
| Range | `0.0` – `5.0` |

### NoiseCaveNoodleScale

Noodle tunnel density multiplier. `0` turns noodle caves off.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` |
| Range | `0.0` – `5.0` |

### NoiseCavePillarScale

Pillar thickness/quantity multiplier in cheese caves. `0` turns pillars off.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` |
| Range | `0.0` – `5.0` |

### NoiseCaveCheeseOffset

Added to the `cave_cheese` noise before it is clamped to -1..1. Cheese caverns open where this term plus the cave layer term (4 × `cave_layer`²) is 0 or below, before pillars, the bedrock protection, the damping near the surface (see [`NoiseCavesEnabled`](#noisecavesenabled)) and `NoiseCaveFinalDensityScale`/`Offset` are applied, so a lower value gives larger and more cheese caverns. Vanilla 26.4 uses 0.27; the default 0.35 gives slightly smaller caverns. The value is applied as a 32-bit float, like vanilla's constant.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.35` |
| Range | `-1.0` – `1.0` |

### NoiseCavePillarCutoff

Pillars stand where the `pillars` noise is at least this value (vanilla's `range_choice` on `overworld/caves/pillars`). A lower value gives more and thicker pillars. On its own a pillars value of 0 or below never keeps rock, but with a cutoff of 0 or below such a value can still replace a more open cave value, and after the bedrock protection, the final density scale and offset and the interpolation that can change whether a block is carved, so a negative cutoff is not the same as 0. As in vanilla, noodle caves are added after the pillars, so noodle tunnels cut through them. Vanilla 26.4 uses 0.03; the default 0.15 keeps only the strongest pillars.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.15` |
| Range | `-1.0` – `1.0` |

### NoiseCaveBottomSlide

Vanilla's bottom slide. Over the lowest 24 blocks of the world (Y -64 to -40 in the overworld) the noise cave density is blended towards solid rock, to vanilla's `0.1171875` at the very bottom, so caves thin out towards bedrock and less of the deepest floor is lava, as in vanilla. Noodle caves are left out of the blend, as in vanilla. The range follows the world's `MinY`, as vanilla's slide follows its dimension's minimum height. With `false`, caves reach down to the 5-block bedrock ramp. Only used with `UseModernCaves`.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### NoiseCaveVanillaEvaluation

Evaluates noise caves as vanilla does. Near the surface, at each corner of the 4×8×4 lattice, the corner's terrain density chooses the zone, the entrance term `min(density, 5 × entrances)` or the underground term is taken there, and the result is interpolated with the rest of the caves. The noodle caves join per block, computed there from their own sub-noises (toggle, thickness and the two ridges), each interpolated separately, and after the rest of the caves are scaled to vanilla's final density (`squeeze(0.64 × caves)`), as vanilla's are, so the aquifer and the beardifier see a noodle at vanilla's strength; with `false` the finished noodle value is interpolated from the corners instead, which makes noodle tunnels thinner and rarer than vanilla's, since the ridge term `max(|a|, |b|)` interpolated from the corners is never below the same term of the interpolated ridges. The corners above the surface have a negative terrain density, so in the cell the surface runs through they pull the interpolated term below zero under the surface where an entrance tunnel comes close, and the tunnel opens to the surface; that is where vanilla's cave entrances come from. With `false` the zone and the entrance term are decided per block from the block's own terrain density (see [`NoiseCavesEnabled`](#noisecavesenabled)), so a tunnel opens only where it reaches the surface itself; together with the thinner noodles, a preset then gets about half of vanilla's cave entrances on the same terrain. With `true`, where a preset's terrain density rises much faster than vanilla's within a cell, the same pull carves the top blocks of the terrain and lowers the surface over large areas; that is why it is off by default. Blocks above BTE's noise surface that a structure's terrain adaptation raised are never carved, either way. With `NoiseCaveAquifers: None`, columns under terrain water are evaluated per block either way, exactly as with `false`, so the corners never reach them and this setting opens no dry hole under the water; what can open there with `false` is described under [`NoiseCavesEnabled`](#noisecavesenabled).

With `true` the base column that structures are placed on (behind `getFirstFreeHeight`, which villages, pillager outposts and other jigsaw structures, `/locate` and structure starts use) holds the noise caves too, filled by the aquifer with `NoiseCaveAquifers: Vanilla`, as vanilla's column holds its final density; vanilla's carvers and other structures stay out of it, as in vanilla. One height query then costs about six times as much as with `false`, and `/locate structure` takes about twice as long (on DefaultPreset 0.27 s against 0.14 s on average; vanilla takes 0.47 s on its own terrain). The query has two known limits. It uses the preset's cave scales, not an underground biome's own `Cave…Scale` settings, so where underground biomes scale their caves, a structure can be placed by caves that differ from the carved ones. With `NoiseCaveAquifers: None` it takes a column to be under water when its top is below the preset's `WaterLevelMax`, while carving looks at the column's real top block, so the two can disagree where a biome's own water level differs from it. DefaultPreset is affected by neither.

With `true`, structures whose terrain adaptation is `beard_thin` (villages, pillager outposts) also shape the caves under them, as vanilla's beardifier does when it adds them to the final density its caves come from: below a piece's floor, cave blocks are kept as rock by vanilla's formula, so cave mouths under houses are filled instead of leaving them standing over a hole. Only that positive part is added. Above the floor vanilla's term is negative and clears rock, but BTE's terrain fill has already shaped the ground around these structures with its own kernel, and the negative part would cut it a second time: on DefaultPreset it lowered the ground in the 12 blocks around village pieces in 3.8 % of the columns, and left less ground above the floors than vanilla has. These structures stay in the terrain fill, which raises their floors; the height query stays without them, as vanilla's does. Only used with `UseModernCaves` and `NoiseCavesEnabled`.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### NoiseCaveBeardifier

Structures whose terrain adaptation is `beard_box` or `encapsulate` (ancient cities, trial chambers) shape the rock around them as vanilla's beardifier does. The beardifier is added per block to the cave density where noise caves are carved, on the scale of vanilla's final density, as vanilla adds it to its own (with `NoiseCaveVanillaEvaluation: false` BTE's noodle caves sit inside that scaled density, while vanilla adds its noodles unscaled, so noodles stop slightly further from these structures than in vanilla; with `true` they join unscaled, as in vanilla): inside and above the floor of an ancient city's pieces the rock is cleared, so the city stands in open space as in vanilla; around a trial chamber the rock is kept, so noise caves do not cut through it. The same density goes to the aquifer. BTE's terrain fill then leaves these structures out of its own structure kernel (the 1.16 kernel it applies to every jigsaw structure), so they are not adapted twice. Structures with other adaptations, such as villages (`beard_thin`), stay with the terrain fill (with [`NoiseCaveVanillaEvaluation`](#noisecavevanillaevaluation) they also keep the caves under them filled). The term can only clear or keep rock that the terrain fill placed; it cannot add rock where the fill left air.

With `false`, all of them go through the terrain fill's kernel, and ancient cities sit mostly in solid rock apart from their own template air. Only used with `UseModernCaves`.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### NoiseCaveVanillaCarvers

Also runs vanilla's `minecraft:cave` and `minecraft:cave_extra_underground` carvers on top of noise caves, as vanilla does. BTE-built biomes carry no carvers, so they get both, with the carver seeds vanilla gives them (carver indices 0 and 1, the way `RavinesEnabled` runs the vanilla canyon at index 2); a biome with its own cave-type carver (a template biome, or a modded carver) keeps only its own. The carvers add the narrow winding tunnels vanilla has besides its noise caves, and with them much of the cave surface that sculk, moss and dripstone grow on, so presets that turn this on may want a higher `NoiseCaveCheeseOffset` to keep the total amount of cave air. What the tunnels fill with is set by [`NoiseCaveAquifers`](#noisecaveaquifers), as for the canyon. Chunks the carvers reach then build an aquifer for the carving mask, which costs generation time. Where a carver crosses a noise cave or the open air of a valley, nothing changes: no fluid is placed there. With `false`, BTE-built biomes run no vanilla cave carvers; template biomes still run their `minecraft:cave_extra_underground` (it is not among the default carvers noise caves replace), and with legacy caves it counts as a custom cave carver, which turns BTE's legacy caves off in that biome. Only used with `UseModernCaves`.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### NoiseCaveVeinsEnabled

Second switch of the large ore veins, next to the `NoiseParamOre...` settings that shape them. The veins generate when this setting and [`OreVeinsEnabled`](#oreveinsenabled) are both `true`, whatever `UseModernCaves` says.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### NoiseCaveAquifersEnabled

Whether an aquifer is built (and its noises are used). Despite the name it does not fill noise caves; [`NoiseCaveAquifers`](#noisecaveaquifers) does. Only used with `NoiseCaveAquifers: Vanilla`. When `false`, noise caves then stay dry (with a warning in the log), and vanilla carvers and ravines fill everything they carve below the preset's `WaterLevelMax` with water (lava below Y -54, or below `WaterLevelMax` if that is lower). BTE's legacy carvers (`UseModernCaves: false`) never use the aquifer.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### NoiseCaveAquifers

What fills the space that noise caves, vanilla's cave carvers (`NoiseCaveVanillaCarvers`) and ravines carve out of the terrain. Only used with `UseModernCaves`.

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `None` |
| Options | `None`, `Vanilla` |

- **None** — plain air: caves and ravines stay dry. Tunnels of the carvers and ravines have lava below Y -54 (or below `WaterLevelMax` if that is lower), noise caves have none. A sea, river or lake keeps its water, fills a tunnel or ravine that opens into its bed straight down, and flows on from there.
- **Vanilla** — vanilla's aquifer decides every carved block, as in vanilla's column fill: air, water in pockets with their own fluid levels, rock barriers between pockets with different levels, and lava below Y -54 (and in some deep pockets whose level is below Y -10). The aquifer follows BTE's terrain height, so caves under the sea are flooded to the water level: the aquifer's global fluid level is the `WaterLevelMax` of the biome above (at its 4×4 column), with that biome's `WaterBlock` (after `ReplacedBlocks`), the level and block BTE's terrain fills its water with, and lava below Y -54 as in vanilla. A biome's `WaterLevelMin` is not applied: vanilla's aquifer takes the fluid of its deep pockets from the same global fluid, so below it caves would have no water at all. Where vanilla's deep dark exclusion applies (erosion below -0.225 and more than 115 blocks under the solid surface, or vanilla depth above 0.9 when the preset's deep dark uses `SurfaceDepthReference: Vanilla`), no water or lava pockets form, only the lava below Y -54 remains; the exclusion reads the same erosion and depth as `UndergroundBiomePlacement: Climate`, so it suppresses pockets wherever vanilla's exclusion predicate holds, and with `Climate` placement that covers most of the deep dark the placement puts there (not all of it: as in vanilla, the deep dark box reaches slightly past the exclusion at its erosion edge). It does not follow a deep dark placed with `UndergroundBiomePlacement: Noise3D`, whose regions come from their own noise. Cave entrances and noodle caves may then also open under water; ocean, river and lake water next to a dry carved block, also across a chunk border, is made to flow into it when the chunk is finished. Needs `NoiseCaveAquifersEnabled: true`.

### NoiseCaveAquiferSurfaceDepth

`NoiseCaveAquifers: Vanilla` only. The terrain height the aquifer compares its cells against: where that height (plus 8) is below the water level, cells near it can flood to the water level (deeper cells go through the aquifer's floodedness noise), which is how caves under the sea and near the coast fill with water.

- **0** — the top of BTE's terrain on the 8-block noise grid, about 6 blocks under the real surface.
- **Above 0** — a smooth reference like vanilla's preliminary surface: BTE's smooth column centre (blended biome height, continental extra height and jaggedness, without the 3D noise) lowered until its smooth density reaches this value, put on the 8-block grid and never above the terrain top. The drop scales with the biome volatility the way vanilla's scales with its terrain factor, so it is largest on flat, volatile terrain. Vanilla's own reference sits 16 – 18 blocks under its coasts and sea floors, so it floods many coastal caves to sea level; on DefaultPreset, `40` puts the reference 16 blocks under the coast (`0`: 6 blocks).

Ravines in such presets use the same reference.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.0` |
| Range | `0.0` – `64.0` |

### NoiseCaveVeinMinY

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `-60` |
| Range | `-128` – `320` |

### NoiseCaveVeinMaxY

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `50` |
| Range | `-128` – `320` |

### NoiseCaveDebugCaveTypes

Color cave air by type: yellow = cheese, red = spaghetti, blue = noodle.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### Noise Parameters (Expert)

Each noise parameter has two settings: `FirstOctave` (int, -64 to 64) and `Amplitudes` (comma-separated doubles). These control the Perlin noise octaves used by each cave type.

!!! warning "Expert Only"
    Changing noise parameters can produce broken or unplayable terrain. Only modify these if you understand how noise octaves work.

**Aquifer noise:**

- `NoiseParamAquiferBarrierFirstOctave` / `NoiseParamAquiferBarrierAmplitudes`
- `NoiseParamAquiferFloodednessFirstOctave` / `NoiseParamAquiferFloodednessAmplitudes`
- `NoiseParamAquiferLavaFirstOctave` / `NoiseParamAquiferLavaAmplitudes`
- `NoiseParamAquiferSpreadFirstOctave` / `NoiseParamAquiferSpreadAmplitudes`

**Pillar noise:**

- `NoiseParamPillarFirstOctave` / `NoiseParamPillarAmplitudes`
- `NoiseParamPillarRarenessFirstOctave` / `NoiseParamPillarRarenessAmplitudes`
- `NoiseParamPillarThicknessFirstOctave` / `NoiseParamPillarThicknessAmplitudes`

**Spaghetti 2D noise:**

- `NoiseParamSpaghetti2DFirstOctave` / `NoiseParamSpaghetti2DAmplitudes`
- `NoiseParamSpaghetti2DElevationFirstOctave` / `NoiseParamSpaghetti2DElevationAmplitudes`
- `NoiseParamSpaghetti2DModulatorFirstOctave` / `NoiseParamSpaghetti2DModulatorAmplitudes`
- `NoiseParamSpaghetti2DThicknessFirstOctave` / `NoiseParamSpaghetti2DThicknessAmplitudes`

**Spaghetti 3D noise:**

- `NoiseParamSpaghetti3D1FirstOctave` / `NoiseParamSpaghetti3D1Amplitudes`
- `NoiseParamSpaghetti3D2FirstOctave` / `NoiseParamSpaghetti3D2Amplitudes`
- `NoiseParamSpaghetti3DRarityFirstOctave` / `NoiseParamSpaghetti3DRarityAmplitudes`
- `NoiseParamSpaghetti3DThicknessFirstOctave` / `NoiseParamSpaghetti3DThicknessAmplitudes`
- `NoiseParamSpaghettiRoughnessFirstOctave` / `NoiseParamSpaghettiRoughnessAmplitudes`
- `NoiseParamSpaghettiRoughnessModulatorFirstOctave` / `NoiseParamSpaghettiRoughnessModulatorAmplitudes`

**General cave noise:**

- `NoiseParamCaveEntranceFirstOctave` / `NoiseParamCaveEntranceAmplitudes`
- `NoiseParamCaveLayerFirstOctave` / `NoiseParamCaveLayerAmplitudes`
- `NoiseParamCaveCheeseFirstOctave` / `NoiseParamCaveCheeseAmplitudes`

**Noodle noise:**

- `NoiseParamNoodleFirstOctave` / `NoiseParamNoodleAmplitudes`
- `NoiseParamNoodleThicknessFirstOctave` / `NoiseParamNoodleThicknessAmplitudes`
- `NoiseParamNoodleRidgeAFirstOctave` / `NoiseParamNoodleRidgeAAmplitudes`
- `NoiseParamNoodleRidgeBFirstOctave` / `NoiseParamNoodleRidgeBAmplitudes`

**Ore vein noise:**

- `NoiseParamOreVeininessFirstOctave` / `NoiseParamOreVeininessAmplitudes`
- `NoiseParamOreVeinAFirstOctave` / `NoiseParamOreVeinAAmplitudes`
- `NoiseParamOreVeinBFirstOctave` / `NoiseParamOreVeinBAmplitudes`
- `NoiseParamOreGapFirstOctave` / `NoiseParamOreGapAmplitudes`

---

## Vanilla Structures

Enable/disable and configure spacing for vanilla structure generation.

### Structure Toggles

| Setting | Default | Description |
|---------|---------|-------------|
| `VillagesEnabled` | `true` | Villages |
| `MineshaftsEnabled` | `true` | Mineshafts |
| `StrongholdsEnabled` | `true` | Strongholds |
| `RareBuildingsEnabled` | `true` | Desert pyramids, jungle temples, igloos, swamp huts |
| `WoodlandsMansionsEnabled` | `true` | Woodland mansions |
| `OceanMonumentsEnabled` | `true` | Ocean monuments |
| `NetherFortressesEnabled` | `false` | Nether fortresses |
| `BuriedTreasureEnabled` | `true` | Buried treasure |
| `OceanRuinsEnabled` | `true` | Ocean ruins |
| `PillagerOutpostsEnabled` | `true` | Pillager outposts |
| `BastionRemnantsEnabled` | `true` | Bastion remnants |
| `NetherFossilsEnabled` | `true` | Nether fossils |
| `EndCitiesEnabled` | `true` | End cities |
| `RuinedPortalsEnabled` | `true` | Ruined portals |
| `ShipwrecksEnabled` | `true` | Shipwrecks |

### Structure Spacing & Separation

Spacing = size of the grid cell that holds one candidate (in chunks). Separation = minimum distance. Works like vanilla datapack structure settings.

The settings replace the placement of the vanilla structure set in this dimension only. Structures that keep clear of villages (pillager outposts) follow the new village grid. A pair that is left at its default keeps the placement that vanilla or a data pack gives the structure; the village pair is always applied. The separation has to be smaller than the spacing.

- **Nether fortresses and bastions** share one grid in vanilla. If both pairs differ from their defaults, the fortress settings win.
- **`StrongholdSpacing` and `StrongholdSeparation`** have no effect: strongholds lie in rings, see below.

Changed values count for new chunks. In an existing world the structures in chunks that are already generated stay, and `/locate` and eyes of ender can point to places where nothing was built.

Older versions of OTG wrote the separation of desert pyramids into `DesertPyramidSpacing` too. If OTG has rewritten your preset, both can be `8`. That is not a valid pair, so BTE logs a warning and keeps vanilla's placement. Set the spacing back to `32` or to your own value.

| Structure | Spacing | Separation |
|-----------|---------|------------|
| Village | `34` | `8` |
| Mineshaft | `1` | `0` |
| Stronghold | `1` | `0` |
| Ocean Monument | `32` | `5` |
| End City | `20` | `11` |
| Woodland Mansion | `80` | `20` |
| Buried Treasure | `1` | `0` |
| Ruined Portal | `40` | `15` |
| Shipwreck | `24` | `4` |
| Ocean Ruin | `20` | `8` |
| Bastion Remnant | `27` | `4` |
| Nether Fortress | `27` | `4` |
| Nether Fossil | `2` | `1` |
| Desert Pyramid | `32` | `8` |
| Igloo | `32` | `8` |
| Jungle Temple | `32` | `8` |
| Swamp Hut | `32` | `8` |
| Pillager Outpost | `32` | `8` |

Setting names follow the pattern `<Structure>Spacing` and `<Structure>Separation` (e.g. `VillageSpacing`, `VillageSeparation`).

How large villages are is a setting of the biome, see [VillageSize](biome-config.md#villagesize). `VillageSize` in the DimensionPreset config or in the `WorldConfig.ini` of OTG 1.12 has no effect.

### Stronghold-Specific Settings

Strongholds lie in rings around 0, 0. These settings work as in vanilla's `concentric_rings` placement. With the defaults the strongholds stay where vanilla puts them.

| Setting | Type | Default | Description |
|---------|------|---------|-------------|
| `StrongholdDistance` | `int` | `32` | Distance of the rings, `0` to `1023`. The first ring lies about 4 times this value in chunks from the world center, the next ones 6 times further each |
| `StrongholdSpread` | `int` | `3` | Strongholds in the first ring, `1` to `1023`. Outer rings hold more |
| `StrongholdCount` | `int` | `128` | Strongholds in the dimension, `1` to `4095` |

---

## Custom Structures

### CustomStructureType

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `BO3` |
| Options | `BO3`, `BO4` |

- **BO3** — seed-based placement, simpler, faster
- **BO4** — collision detection, advanced branching, more complex

### BO3AtSpawn

BO3 structure placed at world spawn. Max 32x32 blocks.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

### UseOldBO3StructureRarity

Use pre-1.16 double-rarity system. When `false`, rarity comes only from the `CustomStructure()` resource tag.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### MaximumCustomStructureRadius

Max radius (in chunks) for BO3 CustomStructure objects. Not used for BO4.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `5` |
| Range | `1` – `100` |

### DisableOreGen

Disable all `Ore()`, `UnderWaterOre()`, and `Vein()` biome resources that use ore blocks: the blocks in `#minecraft:ores` and `#c:ores`, and ancient debris.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

---

## Spawn Point

### FixedSpawnPoint

Use `SpawnPointX`, `SpawnPointY`, `SpawnPointZ` and `SpawnPointAngle` as the spawn point of the world. The setting also moves the spawn chunk for `BO3AtSpawn` and for the search for BO4 structures.

- The spawn point is set when the world is created. Existing worlds keep theirs, and `/setworldspawn` can move it later.
- As in vanilla, players appear on the surface at a random place around the point. For the exact column set the game rule `SpawnRadius: 0`.
- In a dimension other than the overworld it is the place where players arrive with `/bte tp` and where they respawn with `RespawnInDimension`.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### SpawnPointX

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |

### SpawnPointY

Height of the spawn point. Players appear on the surface of that column, not inside the ground or in the air.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |

### SpawnPointZ

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |

### SpawnPointAngle

The direction in which players look when they spawn, in degrees: `0` south, `90` west, `180` north, `-90` east. Only used with `FixedSpawnPoint: true`.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.0` |

---

## Portal Settings

Portal configuration for custom BTE dimensions. These settings only apply to custom dimensions — not the overworld, nether, or end.

### PortalBlocks

Block(s) that form the portal frame.

| Property | Value |
|----------|-------|
| Type | `block` |
| Default | `minecraft:quartz_block` |

### PortalColor

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `default` |
| Options | `default`, `beige`, `black`, `blue`, `crystalblue`, `darkblue`, `darkgreen`, `darkred`, `emerald`, `flame`, `gold`, `green`, `grey`, `lightblue`, `lightgreen`, `orange`, `pink`, `red`, `white`, `yellow` |

### PortalMob

The mob that now and then steps out of a portal to this dimension, in place of the zombified piglin of a Nether portal. The chance grows with the difficulty; peaceful difficulty, `/gamerule spawn_mobs false` and `Natural: false` turn it off. An unknown mob logs a warning and leaves the zombified piglin.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `minecraft:zombified_piglin` |

### PortalIgnitionSource

Item used to ignite the portal.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `minecraft:flint_and_steel` |

### PortalMinWidth

Minimum interior portal width.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `2` |
| Range | `1` – `21` |

### PortalMaxWidth

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `21` |
| Range | `2` – `64` |

### PortalMinHeight

Minimum interior portal height.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `3` |
| Range | `2` – `21` |

### PortalMaxHeight

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `21` |
| Range | `3` – `64` |

---

## Dimension Settings

Properties of the dimension itself — height, lighting, physics.

### DimensionType

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `OTG` |
| Options | `OVERWORLD`, `NETHER`, `END`, `OTG` |

Must be `OTG` to use the custom dimension settings below.

### MinY

Minimum Y coordinate. Must be a multiple of 16.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `-64` |

### Height

Total world height. Must be a multiple of 16.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `384` |

### LogicalHeight

Maximum height for nether portal placement and chorus fruit teleportation. Cannot exceed Height.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `384` |

### FixedTime

Fixed time of day (in ticks). `-1` = normal day/night cycle. `6000` = perpetual noon. `18000` = perpetual midnight.

| Property | Value |
|----------|-------|
| Type | `long` |
| Default | `-1` |
| Range | `-1`, `0` – `24000` |

### HasSkylight

Dimension has a sky and sunlight. `false` for nether/end-like dimensions.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### HasCeiling

Dimension has a ceiling. Affects mob spawning, weather, and map rendering. `true` for nether-like dimensions.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### UltraWarm

Water evaporates and sponges dry instantly. `true` for nether-like dimensions.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### Natural

When `false`, compasses spin randomly, beds don't work, and mobs won't spawn from portals.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### CoordinateScale

Block travel ratio relative to other dimensions. `1.0` = normal (overworld). `8.0` = nether-style (1 block = 8 in overworld).

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` |

### CreateDragonFight

Starts vanilla's dragon fight in this dimension: the Ender Dragon, ten obsidian pillars with end crystals, the exit portal, a gateway for each of the first 20 dragons, and four end crystals on the exit portal to bring the dragon back. It works in the End slot of a WorldPreset and in every other BTE dimension, several at a time; each one has its own fight, which is saved with the world.

- The fight takes place around 0, 0 and starts when a player comes near. The pillars reach up to Y 76 to 103 and the gateways are at Y 75, whatever the terrain looks like, so keep the terrain there below about Y 70.
- The exit portal leads to the respawn point of the player, also from a dimension with `RespawnInDimension: true`. Outside the End slot there are no credits.
- Every other End portal in the dimension, such as the one of a stronghold, leads to The End as in vanilla. In the End slot every End portal leads out, also as in vanilla.
- A gateway leads about 700 to 1000 blocks away. If there is no end stone on the surface, vanilla places a small island of it as landing place. The first use of a gateway generates chunks on the way and can stop the server for some seconds.
- The pillars are placed when the chunks generate. In chunks that exist already there are none. If an existing world was made from a preset with `CreateDragonFight: true`, the dragon and the exit portal appear at the next visit, without pillars.
- Only for `DimensionType: OTG`. Presets with `DimensionType: END` use vanilla's dimension type, which always has the fight; `OVERWORLD` and `NETHER` never have it.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### PiglinSafe

Piglins won't convert to zombified piglins.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### BedWorks

Beds can be used to skip time.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### RespawnAnchorWorks

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### HasRaids

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### InfiniBurn

Tag controlling which blocks burn infinitely.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `minecraft:infiniburn_overworld` |

### EffectsLocation

Visual effects style. Use `minecraft:the_nether` for nether fog, `minecraft:the_end` for end sky.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `minecraft:overworld` |

### AmbientLight

Base ambient light level. `0.0` for overworld/end, `0.1` for nether.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.0` |

### MonsterSpawnLightLevel

Maximum light level at which monsters can spawn.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `7` |
| Range | `0` – `15` |

### MonsterSpawnLightVariationMin

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |
| Range | `0` – `15` |

### MonsterSpawnLightVariationMax

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `7` |
| Range | `0` – `15` |

---

## Falling and Climbing into Another Dimension

A dimension can lead into another one through its bottom and its top. A preset with floating islands over a second preset with land below needs one line in each file:

```properties
# In the preset Skylands
DimensionBelow: Flatlands
# In the preset Flatlands
DimensionAbove: Skylands
```

- **Falling:** the player arrives at the top of the dimension below, over the same place, and keeps falling. **Without help this fall is deadly,** as in OTG 1.12.2. Slow falling, boots with feather falling, an elytra and water help as everywhere: effects stay, a glide goes on, and wings can be opened after the arrival. The fall counts from where it began in the dimension above. In a dimension with a ceiling, such as the Nether, the player arrives on the ground instead.
- **Climbing:** the player arrives on the nearest ground, up to 16 blocks away. Where there is none, BTE places one block of grass: on the water of an ocean, on a sea of lava, or at the bottom of an empty world.
- **The place is the same** in both dimensions. With a different [CoordinateScale](#coordinatescale) it is converted as for a portal. BTE keeps 16 blocks away from the world border.
- **Only players** trigger it, as in OTG 1.12.2. What a player rides comes along. Mobs and items without a player fall into the void as usual, and spectators stay where they are.
- A [WorldPreset](world-presets.md#dimension-rules) can set the same things for a world or for one dimension, also for dimensions without a BTE preset.

### DimensionBelow

Players who fall below `DimensionBelowHeight` go to this dimension. Empty means that nothing happens.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

Write one of these:

- the name of a preset, as it is called in `DimensionPresets/`: `Skylands`
- the id of a dimension: `bte:skylands`, `minecraft:overworld`, `minecraft:the_nether`
- `overworld`, `the_nether` or `the_end`

If the world has no such dimension, BTE writes one line into the log and nothing happens.

### DimensionAbove

Players who get above `DimensionAboveHeight` go to this dimension. Names as for `DimensionBelow`.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

### DimensionBelowHeight

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | *(empty)*: the bottom of the dimension, which is its `MinY` |

The lowest value that counts is 60 blocks under `MinY`, so that players are gone before the void hurts them.

### DimensionAboveHeight

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | *(empty)*: the top of the dimension, `MinY` + `Height` |

In OTG 1.12.2 the defaults were `0` and `256`, the bottom and top of every world. If both heights together leave no room to stand in, BTE turns both directions off and says so in the log.

---

## Rules for Players

What players can do in a dimension, and what they are told and given there. These settings are from OTG 1.12.2 and read the same files. They work whatever `OverrideGameRules` says, and a [WorldPreset](world-presets.md#dimension-rules) can override each of them for a world or for one dimension.

### GravityFactor

How strongly everything falls. `0.04` is half the gravity: jumps are higher, falls slower, and a fall hurts only from 15 blocks on.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.08`, the gravity of Minecraft |
| Range | `0` to `1` |

- **It works for** players, mobs, items, arrows and other thrown things, TNT, falling blocks, boats, minecarts and experience orbs. Players need no mod for it, also not on Paper.
- **Fall damage** follows the formula of OTG 1.12.2. With half the gravity it starts at 15 blocks instead of 3, and each further block does a quarter of the damage. With more gravity than usual it starts earlier and grows faster, but unlike in 1.12.2 a fall of one block is always safe, so that jumping does not hurt.
- **A boat with a player in it** falls as fast as usual, because the player's own game moves it. Fishing hooks keep the usual gravity too, as in 1.12.2.
- With `0` nothing falls any more.

### PlayersCanBreakBlocks

With `false` no player can break blocks in this dimension. This includes creative mode and operators, as in OTG 1.12.2.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### PlayersCanPlaceBlocks

With `false` no player can place blocks in this dimension, again including creative mode and operators. This counts for everything that becomes a block: also redstone, string, seeds, and buckets of powder snow. Buckets of water and lava, flint and steel, and tools still work.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### ExplosionsCanBreakBlocks

With `false` explosions break no blocks and start no fire. They still hurt and push players and mobs; in OTG 1.12.2 the whole explosion was cancelled.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### WelcomeMessage

A chat message for a player who enters the dimension, and at every login there. Color codes such as `§a` work.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

### DepartMessage

A chat message for a player who leaves the dimension for another one.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

### Items

| Setting | When |
|---------|------|
| `ItemsToAddOnJoinDimension` | Given to a player who enters the dimension |
| `ItemsToRemoveOnJoinDimension` | Taken from a player who enters the dimension |
| `ItemsToAddOnLeaveDimension` | Given to a player who leaves the dimension |
| `ItemsToRemoveOnLeaveDimension` | Taken from a player who leaves the dimension |
| `ItemsToAddOnRespawn` | Given to a player who respawns in the dimension after death |

All of them are empty by default. Each item stands in braces, with its name and the amount in quotes:

```properties
ItemsToAddOnJoinDimension: { "minecraft:bread", "5" }, { "diamond_sword[enchantments={sharpness:5}]", "1" }
ItemsToRemoveOnLeaveDimension: { "diamond_sword", "-1" }
```

- **The name** is written as in `/give`, with or without `minecraft:` and with components in brackets. A quote inside of it needs a backslash: `\"`.
- **The format of OTG 1.12.2** works too: name, amount, data value and NBT, such as `{ "diamond_sword", "1", "0", "{ench:[{id:16,lvl:5}]}" }`. With a data value, BTE reads the name as 1.12.2 did: `"wool", "1", "14"` is red wool, and `"melon", "1", "0"` the slice.
- **What is taken away** comes from the inventory and then from the ender chest. The amount `-1` takes all of it. In the old format the data value has to match, and `-1` fits every value. An item with more enchantments than the setting names is taken too. BTE does not look into shulker boxes and bundles.
- **If the inventory is full,** the items lie on the ground, and only this player can pick them up.
- **An item with a mistake** is left out, and the log names it.

When a player counts as entering and leaving:

- **Every way counts:** portals, commands, and [falling or climbing](#falling-and-climbing-into-another-dimension). First come the items of the dimension the player leaves, then those of the new one.
- **Logging out and in changes nothing.** Only the first login of a new player counts as entering. In OTG 1.12.2 every login gave the items again.
- **Respawning in another dimension** counts as leaving the one and entering the other, and then come the items of `ItemsToAddOnRespawn`. In OTG 1.12.2 only the last ones came.
- **Players who were in the dimension before you added items** get nothing until they enter it again.
- **Spectators** get no messages and no items, and lose none. When they play again, in another dimension than before, they leave the old one and enter the new one at that moment. Where they were in between does not matter.

---

## GameRules

Per-dimension GameRule overrides. Set `OverrideGameRules: true` to enable.

These can also be overridden at the WorldPreset YAML level — see [WorldPreset YAML](world-presets.md) for the 3-layer hierarchy.

### OverrideGameRules

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### Vanilla Behavior

| Setting | Type | Default | Description |
|---------|------|---------|-------------|
| `DoFireTick` | `boolean` | `true` | Fire spreads and causes damage |
| `MobGriefing` | `boolean` | `true` | Mobs can destroy blocks |
| `KeepInventory` | `boolean` | `false` | Keep items on death |
| `DoMobSpawning` | `boolean` | `true` | Natural mob spawning |
| `DoMobLoot` | `boolean` | `true` | Mobs drop loot |
| `DoTileDrops` | `boolean` | `true` | Blocks drop when broken |
| `DoEntityDrops` | `boolean` | `true` | Entities drop items |
| `NaturalRegeneration` | `boolean` | `true` | Player health regeneration |
| `DoDaylightCycle` | `boolean` | `true` | Day/night cycle |
| `DoWeatherCycle` | `boolean` | `true` | Weather changes |

### Command & Admin

| Setting | Type | Default | Description |
|---------|------|---------|-------------|
| `CommandBlockOutput` | `boolean` | `true` | Command blocks show output |
| `LogAdminCommands` | `boolean` | `true` | Log admin commands |
| `SendCommandFeedback` | `boolean` | `true` | Show command feedback |
| `ShowDeathMessages` | `boolean` | `true` | Death messages |
| `AnnounceAdvancements` | `boolean` | `true` | Advancement announcements |

### Spawning & Limits

| Setting | Type | Default | Description |
|---------|------|---------|-------------|
| `SpawnRadius` | `int` | `10` | Spawn protection radius |
| `RandomTickSpeed` | `int` | `3` | Block update frequency |
| `MaxEntityCramming` | `int` | `24` | Max entities in one block |
| `MaxCommandChainLength` | `int` | `65536` | Max command chain |
| `MaxCommandForkCount` | `int` | `65536` | Max command fork depth |
| `CommandModificationBlockLimit` | `int` | `32768` | Blocks modifiable by commands |

### Movement & Mechanics

| Setting | Type | Default | Description |
|---------|------|---------|-------------|
| `DisableElytraMovementCheck` | `boolean` | `false` | Disable elytra speed check |
| `SpectatorsGenerateChunks` | `boolean` | `true` | Spectators load chunks |
| `DoLimitedCrafting` | `boolean` | `false` | Only unlocked recipes craftable |

### Damage

| Setting | Type | Default | Description |
|---------|------|---------|-------------|
| `DrowningDamage` | `boolean` | `true` | Drowning damage |
| `FallDamage` | `boolean` | `true` | Fall damage |
| `FireDamage` | `boolean` | `true` | Fire damage |
| `FreezeDamage` | `boolean` | `true` | Freeze damage |

### Mob Behavior

| Setting | Type | Default | Description |
|---------|------|---------|-------------|
| `DoInsomnia` | `boolean` | `true` | Phantoms spawn |
| `DoPatrolSpawning` | `boolean` | `true` | Patrols spawn |
| `DoTraderSpawning` | `boolean` | `true` | Wandering traders |
| `ForgiveDeadPlayers` | `boolean` | `true` | Mobs forget dead players |
| `UniversalAnger` | `boolean` | `false` | Mobs share anger |
| `DisableRaids` | `boolean` | `false` | Disable raids |
| `DoWardenSpawning` | `boolean` | `true` | Wardens spawn |

### Explosions & Decay

| Setting | Type | Default | Description |
|---------|------|---------|-------------|
| `BlockExplosionDropDecay` | `boolean` | `true` | Block explosion drop decay |
| `MobExplosionDropDecay` | `boolean` | `true` | Mob explosion drop decay |
| `TntExplosionDropDecay` | `boolean` | `false` | TNT explosion drop decay |

### Liquids

| Setting | Type | Default | Description |
|---------|------|---------|-------------|
| `WaterSourceConversion` | `boolean` | `true` | Water forms source blocks |
| `LavaSourceConversion` | `boolean` | `false` | Lava forms source blocks |
| `DoVinesSpread` | `boolean` | `true` | Vines spread |

### Miscellaneous

| Setting | Type | Default | Description |
|---------|------|---------|-------------|
| `ReducedDebugInfo` | `boolean` | `false` | Less debug info on F3 |
| `DoImmediateRespawn` | `boolean` | `false` | Skip death screen |
| `ProjectilesCanBreakBlocks` | `boolean` | `true` | Projectiles break blocks |
| `EnderPearlsVanishOnDeath` | `boolean` | `true` | Ender pearls vanish on death |
| `GlobalSoundEvents` | `boolean` | `true` | Sounds heard everywhere |
| `PlayersNetherPortalDefaultDelay` | `int` | `80` | Portal cooldown (ticks) |
| `PlayersNetherPortalCreativeDelay` | `int` | `1` | Creative portal cooldown |
| `PlayersSleepingPercentage` | `int` | `100` | % players to skip night |
| `SnowAccumulationHeight` | `int` | `1` | Max snow layers |
| `SpawnChunkRadius` | `int` | `2` | No longer exists in Minecraft; ignored |
