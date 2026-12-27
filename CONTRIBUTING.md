# Contributing

Bug reports and pull requests are welcome. Keep changes small and focused.

## Reporting a bug

Open an issue and include:

- Minecraft, loader (NeoForge, Forge or Fabric) and Nimbus versions
- GPU and driver, and the graphics API and its version from the F3 screen
- whether a shader pack or another rendering mod is installed
- a screenshot of the clouds and `latest.log` if the game logs a Nimbus error

If the clouds look wrong, say which path is active. The log line `Cloud renderer initialized, path MODERN` tells you. `forceLegacyPath` in `config/nimbus.toml` switches to the OpenGL 3.3 path, so try both. This applies to OpenGL only, not to Vulkan.

## Building and testing

Java 21 is required, plus a Java 17 toolchain for 1.20.1 and Java 25 for 26.x. The build defaults to Minecraft 1.21.1.

```sh
./gradlew build
```

Choose a Minecraft version with `-Pmc=<version>` and build one loader:

```sh
./gradlew :fabric:build -Pmc=1.21.4
./gradlew :neoforge:build -Pmc=1.21.4
./gradlew :forge:build -Pmc=1.20.1
```

This compiles the mod and runs the unit tests. Jars are written to `fabric/build/libs/`, `neoforge/build/libs/` and `forge/build/libs/`. Version pins, loader versions and Fabric API pins live in `gradle/versions/<mc>.properties`.

The renderer is not unit tested, so check rendering changes in the game:

```sh
./gradlew :neoforge:runClient -Pmc=1.21.1
./gradlew :fabric:runClient -Pmc=1.21.1
./gradlew :forge:runClient -Pmc=1.20.1
```

Shaders live in `common/src/main/resources/assets/nimbus/shaders/core`. While the client runs you can edit a shader, run `./gradlew processResources` and press F3+T to reload it without a restart.

## Layout

- `core`: game-free weather, cloud field, wind, fog and config logic. Plain Java with no Minecraft imports, compiled for Java 17 on 1.20.1 and Java 21 on newer versions.
- `common`: shared Minecraft code and resources, including the mixins and shaders.
- `neoforge`, `forge`, `fabric`: loader entry points, events and loader-specific mixins. `forge` is built only for 1.20.1.
- `common/src/<mc>/java`, `neoforge/src/<mc>/java`, `forge/src/<mc>/java`, `fabric/src/<mc>/java`: per-version overrides. A class or resource with the same path in a more specific directory replaces the base one. Loader overrides win over common overrides.

## Code

- Keep the vanilla look. Clouds are blocky on purpose.
- Comments are in English and explain why, not what.
- Keep files small. Split a class before it grows past a few hundred lines.
- Add or update a unit test when you change weather, wind, fog or cloud field logic.

## Commits and pull requests

Commit messages are in English and follow Conventional Commits: `feat:`, `fix:`, `docs:`, `refactor:`, `perf:`, `test:`, `build:`, `ci:`, `chore:`. A scope is optional, for example `fix(render): handle a missing depth texture`. The title is imperative, has no trailing period and stays under 72 characters.

In a pull request that changes rendering, attach a before and after screenshot taken in the same spot.

## License

By contributing you agree that your work is released under LGPL-3.0-or-later.
