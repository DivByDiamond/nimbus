# Changelog

All notable changes to Nimbus are listed here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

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
