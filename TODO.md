# TODO

## Multi-version support: Minecraft 1.19.2 to 26.3

Goal: one repository that builds Nimbus for every Minecraft release from 1.19.2 up to 26.3 on the loaders that exist for it. Today only 1.21.1 on NeoForge works.

Everything marked (check) is from memory and must be verified before work starts. Do not start porting until the research phase is done and this file is updated.

### 1. Research (check everything)

- [ ] Real list of Minecraft releases from 1.19.2 to 26.3 and their naming (1.x and the year-based 26.x).
- [ ] Loaders per version: Forge, NeoForge, Fabric, Quilt. NeoForge does not exist for 1.19.2 (check). Pick the loaders to support.
- [ ] Java per version: 17 for old releases, 21 for 1.20.5 and newer, something newer for 26.x (check).
- [ ] Mappings per loader: Mojang names on Forge and NeoForge, Yarn or Mojang on Fabric (check).
- [ ] What changed in cloud rendering per version. Nimbus hooks `LevelRenderer#renderClouds` with a mixin, and the signature changed between releases (check). Also the 1.21.2 cloud rewrite and the 1.21.5 render pipeline rewrite.
- [ ] How shaders are loaded per version. Nimbus uses its own GL programs from the resource manager (`Shader`, `GlSupport`). Check what still works and what the new pipeline breaks.
- [ ] Config API per loader: `ModConfigSpec` on NeoForge, another one on Fabric and old Forge.
- [ ] Shader pack behavior per version (Iris, Oculus): `ShaderPackCheck`.

### 2. Layout

- [ ] Split the code into a version-free core and thin per-version adapters.
  - core: `WeatherState`, `clouds/field`, `clouds/wind`, `clouds/shade`, `fog/FogModel`, `math`. This is plain Java with tests and no Minecraft imports where possible.
  - adapters: mixin, renderer bridge, config, entrypoint, per loader and version range.
- [ ] Pick the build tool for many versions (Stonecutter or a multi-project Gradle build). Decide after the research.
- [ ] Keep the CI matrix small: build every target, run unit tests once on the core, smoke test the client on a few versions.
- [ ] One jar per Minecraft version and loader. Names like `nimbus-<mod_version>+mc<version>-<loader>.jar`.

### 3. Rollout order

Do not port everything at once. Each step ends with a working jar and a screenshot.

1. [ ] Move the core out of the 1.21.1 NeoForge code. No behavior change.
2. [ ] Fabric on 1.21.1.
3. [ ] 1.20.1 (Forge and Fabric).
4. [ ] 1.21.4 or the last version before the render pipeline rewrite (check).
5. [ ] 1.21.5 and newer up to 1.21.x.
6. [ ] 26.x releases.
7. [ ] 1.19.2.

### 4. Release

- [ ] CurseForge: one project, one file per version and loader. `release.yml` builds the matrix and uploads each jar with its game version id.
- [ ] Modrinth page (optional).
- [ ] README: table of supported versions and loaders. CHANGELOG entry per release.

## Rendering

- [ ] Cubes: thin seams between boxes, check overlap (`BOX_SCALE` in `PuffWriter`).
- [ ] Cubes: yaw of the heap tilts cubes off the vanilla grid. Try snapping or reducing it.
- [ ] Measure GPU cost on a mid-range card at default and maximum draw distance.

## Project

- [ ] Description, topics and social preview on the GitHub repository (`assets/social-preview.png`).
