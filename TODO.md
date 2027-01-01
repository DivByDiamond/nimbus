# TODO

## Multi-version support: Minecraft 1.20.5 to 26.3

Goal (decided by the author on 2026-12-19): one repository that builds Nimbus for NeoForge and Fabric on every Minecraft release from 1.20.5 to 26.3. 26.4 and 26.4.1 are a later step. Released in 1.1.0 (2026-12-24). Later, 1.20.1 was added on Fabric and Forge 47.x (1.2.0); other Forge versions and versions older than 1.20.1 are out of scope.

The research in section 1 is kept as written before porting, for the later 26.4 step.

### 1. Research (done 2026-12-19, sources: NeoForge primers, Fabric meta, Forge files, maven.neoforged.net)

Verified:

- Release versions from 1.19.2: 1.19.2 1.19.3 1.19.4 1.20 1.20.1 1.20.2 1.20.3 1.20.4 1.20.5 1.20.6 1.21 1.21.1 1.21.2 1.21.3 1.21.4 1.21.5 1.21.6 1.21.7 1.21.8 1.21.9 1.21.10 1.21.11 26.1 26.1.1 26.1.2 26.2 26.3 26.4 26.4.1. The newest release is 26.4.1, so "up to 26.3" is not the end.
- Fabric has a stable build for every version in that list.
- Forge is listed for all of them except 1.20.5 and 1.21.2. Forge builds for 26.2 and 26.3 were not opened.
- NeoForge has no build before the 20.2 series (Minecraft 1.20.2). So 1.19.2 to 1.20.1 means Forge or Fabric only. The 21.x series maps to 1.21.x. Latest 26.x tag seen: 26.4.1.3-beta. The per-version NeoForge list for 26.2 to 26.4 was not verified.
- Java: 21 from 1.20.5 (primer line), 25 from 26.1 (26.1 primer). 17 for 1.19.2 to 1.20.4 is from the local modding notes, not re-checked.
- Mappings: official Mojang names. 26.x ships unobfuscated.
- `ResourceLocation` is replaced by `Identifier` in 1.21.11 (1.21.11 primer). Code that targets 1.21.11 and newer needs the new name.

Rendering changes that matter for Nimbus (raw GL programs, `RenderTarget`, `RenderSystem`, `GlStateManager`):

- 1.21.2: `CloudRenderer` class added and `LevelRenderer#renderClouds` moved to it. `ShaderInstance` became `CompiledShaderProgram`. Several `RenderSystem` and `RenderTarget` methods changed or were removed. Raw GL still works.
- 1.21.3: no primer. 1.21.4: small texture and `LevelRenderer` changes. Raw GL still works.
- 1.21.5: shader JSON removed, `RenderPipeline` built in code, `GpuDevice`, `CommandEncoder`, `RenderPass`. `RenderTarget` lost its framebuffer id and bind methods. Many `GlStateManager` and `RenderSystem` GL wrappers are gone. GL classes moved to `com.mojang.blaze3d.opengl`. This is the point where Nimbus' render layer must be rewritten.
- 1.21.6 to 1.21.11: pipeline API keeps changing (`GpuBufferSlice`, uniform types, samplers, `RenderSetup`). The 1.21.11 primer says direct OpenGL "is abstracted away and only accessed through their defined pipelines and RenderSystem". Cloud rendering: `CloudRenderer#render` signature changed several times and cloud height moved to `EnvironmentAttributes#CLOUD_HEIGHT`.
- 26.1: `GlBackend`, raw GL classes still exist. 26.2: Vulkan backend added and selectable in options, shaders compile to SPIR-V. 26.3: render API moved to `com.mojang.renderpearl`, SDL replaces GLFW, `CloudRenderer.render` split into `prepare` and `renderOit`, core shader `rendertype_clouds` renamed `clouds`. Whether any raw GL path survives on the Vulkan backend is not stated anywhere. Assume it does not.

Not verified (must be checked in the game sources of each version before porting):

- The exact signature of `LevelRenderer#renderClouds` for 1.19.2 to 1.21.1 and what replaces the mixin target from 1.21.2.
- `ViewportEvent`, `ClientTickEvent`, `RegisterClientReloadListenersEvent`, `ModConfigSpec` on every version. The primers do not cover mod loader APIs. Fabric and old Forge equivalents are unknown.
- Iris was tested on 1.21.4 and 26.2 only. Oculus is not tested.
- Whether Nimbus can still draw with raw OpenGL on 26.2 and newer.

### Version tiers (from the research)

- Tier A, raw GL stays: 1.20.5 to 1.21.4. Work: loader adapters, mixin target, config API, `ResourceManager` shader loading.
- Tier B, new render API: 1.21.5 to 1.21.11. The cloud passes must be rewritten on `RenderPipeline`, `GpuDevice` and `RenderPass`. Large work, needs a new rendering design, not a port.
- Tier C: 26.1 to 26.4.1. Same rewrite as tier B, plus Vulkan from 26.2 and `renderpearl` from 26.3. Java 25.

Recommendation: ship tier A first. Decide on tiers B and C after the render layer is isolated behind an interface.

### 2. Layout

- [ ] Split the code into a version-free core and thin per-version adapters.
  - core: `WeatherState`, `clouds/field`, `clouds/wind`, `clouds/shade`, `fog/FogModel`, `math`. This is plain Java with tests and no Minecraft imports where possible.
  - adapters: mixin, renderer bridge, config, entrypoint, per loader and version range.
- [ ] Pick the build tool for many versions (Stonecutter or a multi-project Gradle build). Decide after the research.
- [ ] Keep the CI matrix small: build every target, run unit tests once on the core, smoke test the client on a few versions.
- [ ] One jar per Minecraft version and loader. Names like `nimbus-<mod_version>+mc<version>-<loader>.jar`.

### 3. Rollout order

Do not port everything at once. Each step ends with a working jar and a screenshot. Every step is done for NeoForge and Fabric, plus Forge on 1.20.1.

1. [x] Move the core out of the 1.21.1 NeoForge code into a `core` module (19 classes, 6 test classes, 49 tests unchanged). No behavior change. Java 21 is the floor now (1.20.5 and newer), so core builds with `--release 21`. `CloudSettings` stays in the mod because it reads `CloudConfig`.
2. [x] Multi-version build layout (Stonecutter or similar), loader adapters, Fabric on 1.21.1.
3. [x] 1.20.5, 1.20.6, 1.21, 1.21.1 (same render code, mixin and loader differences only).
4. [x] 1.21.2 to 1.21.4 (`CloudRenderer` class and shader program changes, raw GL still works).
5. [x] Render layer interface in front of the GL code: `CloudBackend`, the OpenGL one is in `clouds/gl`.
6. [x] 1.21.5 to 1.21.11. The game still runs on OpenGL there, so the GL renderer stayed; only the game hooks differ.
7. [x] 26.1 to 26.3 (Java 25). Vulkan has its own backend from 26.2 (tested on lavapipe only). 26.3 was only run on software renderers.
8. [ ] 26.4 and 26.4.1.
9. [x] 1.20.1 on Fabric and Forge 47.x (Java 17 toolchain, `forge` module).

### 4. Release

- [x] CurseForge: one project, one file per version and loader. `release.yml` builds the matrix and uploads each jar with its game version id.
- [ ] Modrinth page (optional).
- [x] CHANGELOG entry per release.

## Rendering

- [ ] Cubes: thin seams between boxes, check overlap (`BOX_SCALE` in `PuffWriter`).
- [ ] Cubes: yaw of the heap tilts cubes off the vanilla grid. Try snapping or reducing it.
- [x] Bug: inside a cloud the inner faces of the cubes showed. A haze covers the view now (`CameraImmersion`).
- [x] Bug: a near corner turned transparent and hid the clouds behind. The near fade is per box now and much shorter.
- [x] Measure the GPU time of the cloud pass. RTX 2060 SUPER, 1920x1080, NeoForge 1.21.4, one sample per case, `NIMBUS_GPU_STATS=1` logs it:
  - distance 1024, half resolution (default): 0.4-0.5 ms clear, 1.7-2.1 ms rain
  - distance 1024, full resolution: 0.6-0.7 ms clear, 6.5-6.8 ms rain
  - distance 2048, half resolution: 0.4-0.5 ms clear, 1.9-2.1 ms rain
  - distance 2048, full resolution: 4.4-5.0 ms clear, 8.4-9.7 ms rain
- [ ] Optimize the rain deck first, it costs the most. The cost follows the pixel count, so cut overdraw (cap it, exit early when almost opaque). Measure on a weak card before doing more.

- [ ] Check Distant Horizons on 26.x in the game. Only 1.20.1, 1.21.1 and 1.21.11 were run.
- [x] With Distant Horizons the clouds faded out at the vanilla far plane, well before the LOD terrain ended. They
  follow the DH render distance now (`followFarTerrain`, `farDrawDistance`).
- [ ] Idea: clouds flow around tall builds (towers, skyscrapers) instead of passing through them. Open questions:
  how to find them cheaply (heightmap of loaded chunks above the cloud base?), whether heaps bend, split or just
  thin out near a build, and how it looks with the wind. Only loaded chunks know the builds, far clouds stay as now.
- [ ] Vulkan (26.2+): cloud windows of a new shape replace the old at once; the cross-fade is in the OpenGL path only.
- [ ] Vulkan (26.2+): the far cube smoothing, the flat riser shading and the near haze (thickness split at
  `HAZE_NEAR`..`HAZE_FAR`) are in the OpenGL shaders only; Vulkan still has the old flat haze by immersion.

## Project

- [ ] Description, topics and social preview on the GitHub repository (`assets/social-preview.png`).
