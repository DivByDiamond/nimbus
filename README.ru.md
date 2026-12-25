# Nimbus

[English](README.md) | Русский

Объёмные облака для Minecraft 1.20.5 до 1.21.4 на NeoForge и Fabric. Nimbus заменяет ванильные облака блочными кучами с объёмом, светом и тенью. Они остаются похожими на Minecraft.

[Трейлер на YouTube](https://youtu.be/UhAqlklihYI)

![Облака Nimbus](assets/screenshot.png)

![Облака над рекой в саванне](assets/shots/savanna-day.jpg)

![Закат над океаном](assets/shots/ocean-sunset.jpg)

![Закат над горами](assets/shots/mountain-sunset.jpg)

## Что делает мод

- Заменяет ванильные облака через mixin на `LevelRenderer#renderClouds`, а с 1.21.2 на `CloudRenderer#render`. Измерения со своим рендером облаков оставляют его.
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

## Поддерживаемые версии

| Minecraft | NeoForge | Fabric Loader | Fabric API |
| --- | --- | --- | --- |
| 1.20.5 | 20.5.21-beta | 0.20.1 | 0.97.8+1.20.5 |
| 1.20.6 | 20.6.144 | 0.20.1 | 0.100.8+1.20.6 |
| 1.21 | 21.0.167 | 0.20.1 | 0.102.0+1.21 |
| 1.21.1 | 21.1.265 | 0.20.1 | 0.116.19+1.21.1 |
| 1.21.2 | сборки нет | 0.20.1 | 0.106.1+1.21.2 |
| 1.21.3 | 21.3.100 | 0.20.1 | 0.114.1+1.21.3 |
| 1.21.4 | 21.4.161 | 0.20.1 | 0.119.4+1.21.4 |

## Сборка

Нужна Java 21. По умолчанию собирается Minecraft 1.21.1.

```sh
./gradlew build
```

Версия Minecraft выбирается свойством `-Pmc=<версия>`. Один загрузчик можно собрать отдельно:

```sh
./gradlew :fabric:build -Pmc=1.21.4
./gradlew :neoforge:build -Pmc=1.21.4
```

Jar появится в `fabric/build/libs/` и `neoforge/build/libs/`, имя вида `nimbus-<mod_version>+mc<версия>-<загрузчик>.jar`. На NixOS запускайте dev-клиент через `scripts/run-client-nixos.sh`.

## Лицензия

LGPL-3.0-or-later. См. [LICENSE](LICENSE).
