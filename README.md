# Create: Orbital

Космический инженерный мод для **Minecraft 1.21.1 / NeoForge**. Проект вдохновлён играми о конструировании ракет и исследовании космоса, но использует блочные постройки Minecraft, Create и физическую экосистему Aeronautics / Sable.

> **Текущий статус:** Stage 1 — технический каркас. Игровые механики ещё не реализованы.

## Цели проекта

- Сборка ракет из отдельных блоков и готовых модулей.
- Обязательное превращение ракеты в физическую конструкцию через Physical Assembler и соединение блоков клеем.
- Интеграция с Create, Create Aeronautics, Sable и Create Propulsion: Simulated.
- Полуреалистичная игровая физика полёта и ступеней.
- Единая орбитальная модель и отдельные измерения поверхностей планет.
- Солнечная система, атмосферы, теплозащита, посадки и исследование миров.
- Общая карта физических построек: ракеты, ступени, станции, спутники, базы и роверы.
- Позднее: скафандры, кислород, давление, температура и системы жизнеобеспечения.

## Текущая техническая платформа

| Компонент | Значение |
|---|---|
| Minecraft | 1.21.1 |
| Loader | NeoForge |
| Java | 21 |
| Build system | Gradle + ModDevGradle |
| Mod ID | `create_orbital` |
| Java package | `dev.tigykalash.createorbital` |

Интеграции с Create, Aeronautics, Sable и Propulsion будут добавляться после отдельной проверки совместимости и API. В начальном каркасе они пока не объявлены обязательными зависимостями.

## Сборка

Требуется 64-битный JDK 21.

**Windows:**
```powershell
.\gradlew.bat clean build
```

**Linux / macOS:**
```bash
./gradlew clean build
```

Готовый мод будет находиться в `build/libs/`.

## Разработка

- [Дорожная карта](docs/ROADMAP.md)
- [Архитектура](docs/ARCHITECTURE.md)
- [Инструкция по разработке и проверкам](docs/DEVELOPMENT.md)

## Принципы разработки

1. Сначала стабильная интеграция с физикой Aeronautics / Sable, затем собственная космическая логика.
2. Не создавать вторую физическую систему, если нужная возможность уже предоставлена зависимостями.
3. Сервер является источником истины для координат и состояния физических построек.
4. Далёкие аппараты должны сохраняться и отображаться на карте без постоянной загрузки их чанков.
5. Каждая крупная механика сопровождается тестами сохранения, перезапуска и мультиплеера.

## Rocket constructor (Dev.8)

The server-side Vehicle Assembly Building prototype supports blueprint creation, starter template, placement, move, orientation, stage assignment, removal, clear, inspection and preflight validation. Open [docs/ROCKET_CONSTRUCTOR.md](docs/ROCKET_CONSTRUCTOR.md) for commands and [designs/blockbench](designs/blockbench) for editable 3D Blockbench files.
