# Changelog

All notable changes to Nimbus are listed here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.2.0] - 2027-01-02

### Added

- Support for Minecraft 1.20.1 on Fabric and Forge 47.x. The Forge jar also runs on NeoForge 47.1.
- Clouds reach as far as Distant Horizons terrain, or a render distance raised by Bobby, up to 6144 blocks by
  default. Far heaps are built from fewer, bigger boxes.
- Settings `brightness`, `followFarTerrain` and `farDrawDistance`, in English and Russian.

### Changed

- Fog banks are off by default.

### Fixed

- Clouds no longer draw over Distant Horizons terrain on OpenGL.
- All clouds vanished during a fog bank next to Distant Horizons, which keeps the fog itself off.
- Striped noise inside the heaps: the underside of a puff is one flat face, the low steps between puffs take the
  underside light, and far cubes merge into the shape of their heap.
- Flickering faces in distant clouds: the clouds use their own depth range with a near plane of 2 blocks.
- Clouds jumped when rain or snow started or stopped: each rebuild for the new cover gave the heaps other sizes at
  once. Now the old and the new clouds cross-fade over a second and a half.
- Inside a cloud the view was a flat wash over hard box walls. Now the first blocks of every ray are soft haze as
  thick as the cloud along it: the faces melt into haze as the camera flies in, and the land shows where the ray
  leaves the cloud.

## [1.1.0] - 2026-12-24

### Added

- Support for Minecraft 1.20.5, 1.20.6, 1.21 and 1.21.2 to 26.3 on NeoForge and Fabric (1.21.2 is Fabric only).
- Public API to show your own cloud shape.
- Clouds on Vulkan (Minecraft 26.2 and 26.3).
- Clouds with Iris shader packs. A pack that turns vanilla clouds off also hides Nimbus, unless
  `showWithShaderPacks` is on.
- Settings screen in the NeoForge mod list and in Mod Menu on Fabric, in English and Russian.
- Settings for cloud amount, cumulus size and amount, each cloud layer and wind speed.

### Fixed

- No clouds with Sodium installed.

### Changed

- The renderer keeps its own OpenGL state and no longer relies on the game's render wrappers.
- The undersides of API shapes are bright.

## [1.0.0]

First standalone release, extracted from the Terra Incognita modpack.

### Added

- Volumetric blocky clouds that replace the vanilla clouds: cumulus, altocumulus and cirrus bands.
- Deterministic weather model: cloud cover is a pure function of game time, so clients agree without networking.
- Wind field that drifts the clouds; rain and thunder thicken the sky into an overcast deck.
- Companion fog banks (rare, deterministic per game day) that also drive cloud shading.
- GPU passes (puff pass and shading composite) with an OpenGL 4.3 fast path and an OpenGL 3.3 fallback.
- Optional half resolution rendering.
- Config file `config/nimbus.toml`.
- Mod icon and metadata links in `neoforge.mods.toml`.
- Vanilla-style face tones (bright tops, darker sides and bottoms) and cubes that dissolve close to the camera.
