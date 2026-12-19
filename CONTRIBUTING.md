# Contributing

Bug reports and pull requests are welcome. Keep changes small and focused.

## Reporting a bug

Open an issue and include:

- Minecraft, NeoForge and Nimbus versions
- GPU and driver, and the OpenGL version from the F3 screen
- whether a shader pack or another rendering mod is installed
- a screenshot of the clouds and `latest.log` if the game logs a Nimbus error

If the clouds look wrong, say which path is active. The log line `Cloud renderer initialized, path MODERN` tells you. `forceLegacyPath` in `config/nimbus.toml` switches to the OpenGL 3.3 path, so try both.

## Building and testing

Java 21 is required.

```sh
./gradlew build
```

This compiles the mod and runs the unit tests. The weather, wind, fog and cloud field logic is tested. The renderer is not, so check rendering changes in the game with `./gradlew runClient`.

Shaders live in `src/main/resources/assets/nimbus/shaders/core`. While the client runs you can edit a shader, run `./gradlew processResources` and press F3+T to reload it without a restart.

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
