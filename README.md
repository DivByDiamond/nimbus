# Nimbus

English | [Русский](README.ru.md)

Volumetric clouds for Minecraft 1.20.5 to 1.21.4 on NeoForge and Fabric. Nimbus replaces the vanilla clouds with blocky cloud heaps that have volume, light and shade. They still look like Minecraft.

![Nimbus clouds](assets/screenshot.png)

![Clouds over a savanna river](assets/shots/savanna-day.jpg)

![Sunset over the ocean](assets/shots/ocean-sunset.jpg)

![Sunset over the mountains](assets/shots/mountain-sunset.jpg)

## What it does

- Replaces the vanilla clouds with a mixin on `LevelRenderer#renderClouds`, or on `CloudRenderer#render` from 1.21.2. Dimensions with their own cloud renderer keep it.
- Three bands: cumulus (base at Y 252 by default), altocumulus and cirrus above it.
- Cloud cover is a function of game time only. Clients agree without any networking.
- Clouds drift with a wind field. Rain and thunder close the sky into one deck.
- Rare fog banks, deterministic per game day, also tint the clouds.
- Draws on the GPU in two passes. OpenGL 4.3 fast path, OpenGL 3.3 fallback, optional half resolution.

Nimbus was extracted from the Terra Incognita modpack, where it was the weather module of the `incognita` mod.

## Configuration

`config/nimbus.toml`:

- `[clouds]`: `enabled`, `cloudBaseOffset` (default 60, cumulus base at Y 252), `density`, `drawDistance`, `halfResolution`, `forceLegacyPath`
- fog: `enabled`, `maxIntensity`, `minDistance`, `frequency`, `morningFog`

## Supported versions

| Minecraft | NeoForge | Fabric Loader | Fabric API |
| --- | --- | --- | --- |
| 1.20.5 | 20.5.21-beta | 0.20.1 | 0.97.8+1.20.5 |
| 1.20.6 | 20.6.144 | 0.20.1 | 0.100.8+1.20.6 |
| 1.21 | 21.0.167 | 0.20.1 | 0.102.0+1.21 |
| 1.21.1 | 21.1.265 | 0.20.1 | 0.116.19+1.21.1 |
| 1.21.2 | no build | 0.20.1 | 0.106.1+1.21.2 |
| 1.21.3 | 21.3.100 | 0.20.1 | 0.114.1+1.21.3 |
| 1.21.4 | 21.4.161 | 0.20.1 | 0.119.4+1.21.4 |

## Building

Java 21 is required. The build defaults to Minecraft 1.21.1.

```sh
./gradlew build
```

Choose a Minecraft version with `-Pmc=<version>` and build one loader if you need it:

```sh
./gradlew :fabric:build -Pmc=1.21.4
./gradlew :neoforge:build -Pmc=1.21.4
```

Jars land in `fabric/build/libs/` and `neoforge/build/libs/`, named `nimbus-<mod_version>+mc<version>-<loader>.jar`. On NixOS start the dev client with `scripts/run-client-nixos.sh`.

## License

LGPL-3.0-or-later. See [LICENSE](LICENSE).
