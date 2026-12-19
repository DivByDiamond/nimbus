# Nimbus

English | [Русский](README.ru.md)

Volumetric clouds for Minecraft 1.21.1 on NeoForge. Nimbus replaces the vanilla clouds with blocky cloud heaps that have volume, light and shade. They still look like Minecraft.

![Nimbus clouds](assets/screenshot.png)

## What it does

- Replaces the vanilla clouds with a mixin on `LevelRenderer#renderClouds`. Dimensions with their own cloud renderer keep it.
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

## Building

```sh
./gradlew build
```

The jar lands in `build/libs/`. On NixOS start the dev client with `scripts/run-client-nixos.sh`. It sets the library path that GLFW needs.

## Requirements

- Minecraft 1.21.1
- NeoForge 21.1.x
- Java 21

## License

LGPL-3.0-or-later. See [LICENSE](LICENSE).
