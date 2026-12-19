# Nimbus

[English](README.md) | Русский

Объёмные облака для Minecraft 1.21.1 на NeoForge. Nimbus заменяет ванильные облака блочными кучами с объёмом, светом и тенью. Они остаются похожими на Minecraft.

![Облака Nimbus](assets/screenshot.png)

## Что делает мод

- Заменяет ванильные облака через mixin на `LevelRenderer#renderClouds`. Измерения со своим рендером облаков оставляют его.
- Три слоя: кучевые (основание на Y 252 по умолчанию), высококучевые и перистые выше.
- Облачность зависит только от игрового времени. Клиентам не нужна сеть, чтобы видеть одно и то же небо.
- Облака плывут по полю ветра. Дождь и гроза смыкают небо в сплошной слой.
- Редкие полосы тумана, одинаковые для всех в течение игрового дня, тоже красят облака.
- Рисует на GPU в два прохода. Быстрый путь на OpenGL 4.3, запасной на OpenGL 3.3, есть режим половинного разрешения.

Мод выделен из сборки Terra Incognita, где был погодным модулем мода `incognita`.

## Настройки

`config/nimbus.toml`:

- `[clouds]`: `enabled`, `cloudBaseOffset` (по умолчанию 60, основание кучевых на Y 252), `density`, `drawDistance`, `halfResolution`, `forceLegacyPath`
- туман: `enabled`, `maxIntensity`, `minDistance`, `frequency`, `morningFog`

## Сборка

```sh
./gradlew build
```

Jar появится в `build/libs/`.

## Требования

- Minecraft 1.21.1
- NeoForge 21.1.x
- Java 21

## Лицензия

LGPL-3.0-or-later. См. [LICENSE](LICENSE).
