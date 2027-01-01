# Nimbus

English | [Русский](README.ru.md)

Volumetric clouds for Minecraft 1.20.1 to 26.3 on Fabric, NeoForge and Forge (1.20.1). Nimbus replaces the vanilla clouds with blocky cloud heaps that have volume, light and shade. They still look like Minecraft.

[Watch the trailer on YouTube](https://youtu.be/UhAqlklihYI)

![Nimbus clouds](assets/screenshot.png)

![Clouds over a savanna river](assets/shots/savanna-day.jpg)

![Sunset over the ocean](assets/shots/ocean-sunset.jpg)

![Sunset over the mountains](assets/shots/mountain-sunset.jpg)

## What it does

- Replaces the vanilla clouds with a mixin on `LevelRenderer#renderClouds`, or on `CloudRenderer#render` from 1.21.2. Dimensions with their own cloud renderer keep it.
- OpenGL on every version. Vulkan on 26.2 and newer.
- Distant Horizons terrain hides the clouds behind it (OpenGL only). DH turns vanilla clouds off by default, which also hides Nimbus: set `enableCloudRendering` and `overrideVanillaGraphicsSettings` to `false` in `config/DistantHorizons.toml`, then turn Clouds on in Video Settings.
- Next to far terrain the clouds reach as far as it does: Distant Horizons LODs, or a render distance raised past the cloud draw distance (Bobby). Up to `farDrawDistance` blocks.
- Works with Sodium and Iris. A shader pack that turns vanilla clouds off also hides Nimbus, unless `showWithShaderPacks` is on.
- Three bands: cumulus (base at Y 252 by default), altocumulus and cirrus above it.
- Cloud cover is a function of game time only. Clients agree without any networking.
- Clouds drift with a wind field. Rain and thunder close the sky into one deck.
- Rare fog banks, deterministic per game day, also tint the clouds. Off by default.
- Draws on the GPU in two passes. OpenGL 4.3 fast path, OpenGL 3.3 fallback, optional half resolution.

Nimbus was extracted from the Terra Incognita modpack, where it was the weather module of the `incognita` mod.

## Configuration

`config/nimbus.toml`. The same settings are available in game from the mod list: NeoForge and Forge show a Config button, and Fabric shows one through ModMenu when ModMenu is installed. Sliders and toggles apply immediately and save to the file; Reset restores the defaults.

- `[clouds]`: `enabled`, `cloudBaseOffset` (default 60, cumulus base at Y 252), `density`, `drawDistance`, `halfResolution`, `forceLegacyPath`
- `[clouds]` appearance: `cover` (cloud amount multiplier, 0.25..2, default 1), `cumulusSize` (cumulus heap size multiplier, 0.5..1.5, default 1), `cumulusAmount` (cumulus heap amount multiplier, 0.25..2, default 1), `cumulus`, `altocumulus`, `cirrus` (band toggles, default on), `windSpeed` (drift speed multiplier, 0..3, default 1), `brightness` (light multiplier, 0.5..1.5, default 1)
- `[clouds]` far terrain: `followFarTerrain` (default on), `farDrawDistance` (2048..8192, default 6144)
- `[clouds]` shader packs: `showWithShaderPacks` (default false) draws Nimbus clouds even when the pack asks for vanilla clouds off; turn the pack's own clouds off in its settings, otherwise there are two cloud layers
- fog: `enabled`, `maxIntensity`, `minDistance`, `frequency`, `morningFog`

## Supported versions

| Minecraft | NeoForge | Forge | Fabric Loader | Fabric API |
| --- | --- | --- | --- | --- |
| 1.20.1 | Forge jar, 47.1 | 47.4.32 | 0.20.1 | 0.92.13+1.20.1 |
| 1.20.5 | 20.5.21-beta | — | 0.20.1 | 0.97.8+1.20.5 |
| 1.20.6 | 20.6.144 | — | 0.20.1 | 0.100.8+1.20.6 |
| 1.21 | 21.0.167 | — | 0.20.1 | 0.102.0+1.21 |
| 1.21.1 | 21.1.265 | — | 0.20.1 | 0.116.19+1.21.1 |
| 1.21.2 | no build | — | 0.20.1 | 0.106.1+1.21.2 |
| 1.21.3 | 21.3.100 | — | 0.20.1 | 0.114.1+1.21.3 |
| 1.21.4 | 21.4.161 | — | 0.20.1 | 0.119.4+1.21.4 |
| 1.21.5 | 21.5.101 | — | 0.20.1 | 0.128.2+1.21.5 |
| 1.21.6 | 21.6.20-beta | — | 0.20.1 | 0.128.2+1.21.6 |
| 1.21.7 | 21.7.25-beta | — | 0.20.1 | 0.129.0+1.21.7 |
| 1.21.8 | 21.8.57 | — | 0.20.1 | 0.136.1+1.21.8 |
| 1.21.9 | 21.9.16-beta | — | 0.20.1 | 0.134.1+1.21.9 |
| 1.21.10 | 21.10.64 | — | 0.20.1 | 0.138.4+1.21.10 |
| 1.21.11 | 21.11.48 | — | 0.20.1 | 0.141.7+1.21.11 |
| 26.1 | 26.1.0.19-beta | — | 0.20.1 | 0.145.1+26.1 |
| 26.1.1 | 26.1.1.15-beta | — | 0.20.1 | 0.145.4+26.1.1 |
| 26.1.2 | 26.1.2.130 | — | 0.20.1 | 0.155.5+26.1.2 |
| 26.2 | 26.2.0.95 | — | 0.20.1 | 0.161.2+26.2 |
| 26.3 | 26.3.0.119 | — | 0.20.1 | 0.170.0+26.3 |

## Building

Java 21 is required, plus a Java 17 toolchain for 1.20.1 and Java 25 for 26.x. The build defaults to Minecraft 1.21.1.

```sh
./gradlew build
```

Choose a Minecraft version with `-Pmc=<version>` and build one loader if you need it:

```sh
./gradlew :fabric:build -Pmc=1.21.4
./gradlew :neoforge:build -Pmc=1.21.4
./gradlew :forge:build -Pmc=1.20.1
```

Jars land in `fabric/build/libs/`, `neoforge/build/libs/` and `forge/build/libs/`, named `nimbus-<mod_version>+mc<version>-<loader>.jar`. On NixOS start the dev client with `scripts/run-client-nixos.sh`.

## License

LGPL-3.0-or-later. See [LICENSE](LICENSE).
