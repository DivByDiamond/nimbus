# Nimbus

**Volumetric cloud generator for Minecraft 1.21.1 (NeoForge).**

Nimbus replaces the vanilla flat clouds with procedurally generated volumetric clouds: cumulus, altocumulus and
cirrus bands that are generated around the player, drift with a wind field, react to rain/thunder and fade out with
the companion fog banks.

Extracted as a standalone mod from the **Terra Incognita** modpack (the `incognita` mod's weather module).

![icon](icon.png)

## Features

- Vanilla clouds are fully replaced (mixin on `LevelRenderer#renderClouds`); dimensions with their own cloud
  renderer keep theirs.
- Three cloud bands at different altitudes (cumulus base configurable, altocumulus and cirrus above).
- Deterministic weather model: cloud cover is a pure function of game time, so all clients agree without
  networking.
- GPU cloud passes (puff pass + shading composite) with an OpenGL 4.3 fast path and an OpenGL 3.3 fallback.
- Optional half-resolution rendering for performance.
- Companion fog banks (rare, deterministic per game day) that also drive cloud shading; configurable.

## Configuration

`config/nimbus.toml`:

- `[clouds]` — `enabled`, `cloudBaseOffset` (default 60 → cumulus base at Y 252), `density`, `drawDistance`,
  `halfResolution`, `forceLegacyPath`
- fog — `enabled`, `maxIntensity`, `minDistance`, `frequency`, `morningFog`

## Building

```sh
./gradlew build
```

The mod jar lands in `build/libs/`.

## Requirements

- Minecraft 1.21.1
- NeoForge 21.1.x
- Java 21

## License

LGPL-3.0-or-later. See [LICENSE](LICENSE).
