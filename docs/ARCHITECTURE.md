# Архитектура Create: Orbital

## Техническая основа

- Minecraft 1.21.1
- NeoForge 21.1.268
- Java 21
- ModDevGradle
- Mod ID: create_orbital
- Package: dev.tigykalash.createorbital

## Основная модель игры

Игровой аппарат — это не чертёж из отдельного окна, а физическая конструкция, построенная блоками в мире Minecraft. Игрок соединяет нужные блоки клеем и превращает конструкцию в физический подуровень средствами Create Aeronautics / Simulated / Sable.

После сборки Orbital обнаруживает командную кабину и компоненты внутри конструкции, присваивает аппарату устойчивую идентичность и рассчитывает его состояние. Управление выполняется из самой кабины.

## Архитектурные принципы

1. Не дублировать физический движок Sable.
2. Использовать Physics Assembler и физические конструкции Aeronautics/Simulated.
3. Использовать Honey Glue / Super Glue в соответствии с правилами выбранной сборки, не создавать свой клей или систему физических соединений.
4. Подключать Create и Propulsion через проверенные API, registry IDs и NeoForge capabilities.
5. Сервер хранит авторитетное состояние аппаратов; клиент отображает телеметрию и передаёт проверенные команды управления.
6. Блоки должны оставаться интерактивными на движущемся подуровне; каждую capability проверять именно после сборки, а не только в обычном мире.
7. Орбитальные аппараты дальнего космоса хранятся в компактном реестре и не требуют постоянно загруженных чанков.
8. При переходах поверхность ↔ атмосфера ↔ орбита нужно сохранять идентичность, состав, ресурсы и состояние аппарата.
9. Все динамические приборы отображают реальные данные или честно показывают «нет данных»; тестовые значения не маскируются под телеметрию.
10. Новые модели и текстуры важных компонентов сначала показываются пользователю для утверждения.

## Подсистемы

- **core:** идентификаторы аппаратов, конфигурация, сохранение мира, сетевой протокол и общие типы.
- **compat:** обнаружение и адаптеры Create, Aeronautics, Simulated, Sable, Create Propulsion: Simulated и Crafts & Additions.
- **blocks:** регистрация собственных блоков, block entities, состояния, рецепты, модели и текстуры.
- **vehicle:** состав аппарата, физическая идентичность, масса, центр масс, ресурсы и привязка блока к аппарату.
- **assembly:** правила обнаружения конструкции, клеевые области, запуск Physics Assembler, проверка состава и жизненный цикл физического подуровня.
- **resources:** топливо, окислитель, рабочие жидкости, кислород, электрическая энергия и их расход/передача.
- **propulsion:** профили двигателей, состояние запуска, throttle и адаптеры к Propulsion; собственные двигатели используют тот же физический путь приложения силы.
- **staging:** порядок запуска и отделения, таймеры, разделители и состояние отделённых секций.
- **cockpit:** block entity командной кабины, экраны MFD, интерактивные кнопки, тумблеры, ручки и динамические приборы.
- **telemetry:** высота, скорость, ускорение, ориентация, атмосферные и ресурсные данные, состояние двигателей и предупреждения.
- **flight:** команды управления, ориентация, RCS, throttle, автопилот и полётные режимы.
- **atmosphere:** параметры атмосферы небесного тела, сопротивление, нагрев, теплозащита и парашюты.
- **orbital:** координаты небесных тел, состояние орбиты, импульс и расчёт манёвров.
- **tracking:** карта планетной системы, реестр объектов, траектории, цели и навигационные маркеры.
- **celestial:** планеты, спутники, измерения и генерация поверхностей.
- **science:** научные приборы, эксперименты, образцы, лаборатории, миссии и прогресс.
- **lifesupport:** кислород, давление, температура, фильтрация, скафандры и EVA.
- **client:** модели, анимации приборов, кабина от первого лица, навигационная карта, HUD и эффекты.

## Повторное использование блоков

- **Жидкостные резервуары:** сначала Create Fluid Tank и баки Propulsion через FluidHandler. Собственные компактные ракетные баки добавляются, если нужна форма, масса, объём или отдельные свойства, которых нет у существующих блоков.
- **Подача топлива:** Create pipes, pumps и valves, если они корректно работают внутри физического подуровня.
- **Двигатели:** сначала Create Propulsion: Simulated. В последующих этапах — собственные Orbital жидкостные, вакуумные, маневровые и твердотопливные блоки. Физическая сила применяется через согласованный механизм Sable ровно один раз.
- **Электричество:** использовать Forge Energy и совместимые аккумуляторы/соединители Crafts & Additions. Собственные генераторы и солнечные панели добавлять как отдельные источники.
- **Корпус:** обычные блоки Create, Copycats+ и блоки Orbital могут составлять оболочку. Не каждый декоративный элемент должен быть специальным блоком мода.
- **Клей и сборка:** Honey Glue / Super Glue и Physics Assembler из экосистемы Simulated/Aeronautics. Orbital проверяет состав и готовность аппарата, но не заменяет физическую систему.

## Командная кабина

**Текущая реализация Dev.63:** в код добавлен блок `create_orbital:command_capsule`, состоящий из 27 моделей частей 3×3×3, с центральной BlockEntity. Утверждённая модель и текстура без крестовидных меток включены в ресурсы. Центральный контроллер сохраняет UUID аппарата и флаг питания авионики; взаимодействие пока диагностическое. Реальная посадка пилота, MFD, датчики, анимация и телеметрия не подключены. Отдельно нужно проверить, сохраняется ли BlockEntity и все части внутри движущегося Aeronautics/Sable подуровня.

Кабина — собственный блок с 3D-моделью, несколькими многофункциональными дисплеями и отдельными физическими элементами приборной панели. Ориентир по компоновке — приложенный пользователем снимок кабины в стиле KSP.

Планируемые данные: высота, скорость, вертикальная скорость, ускорение, ориентация, атмосферное давление/плотность/температура, кислород и давление в отсеке, топливо/окислитель и расход, FE и мощность, тяга, масса, текущая ступень, состояние парашютов/шасси/теплозащиты, орбитальные параметры и научные измерения.

Планируемое взаимодействие: кнопки MFD, переключение страниц, рычаг throttle, тумблеры систем, ручки ориентации и отдельная команда ступени. Стрелки и шкалы анимируются по телеметрии; дисплеи обновляются по данным сервера. Сама кабина должна быть полностью используемой от первого лица.

Новые модели кабины, приборов и блоков должны быть показаны пользователю до интеграции. Текущие .bbmodel в папке designs — исходники/концепты, а не подтверждение работающей игровой реализации.

## Физическая сборка и ограничения

Sable отвечает за физику подуровней, массу и столкновения. Aeronautics/Simulated предоставляет блоки и инструменты сборки. Orbital добавляет идентификацию ракеты, проверку состава, ресурсы, двигатели, полётную логику и космическую симуляцию.

Обязательные тесты после сборки:
1. Create Fluid Tank остаётся доступным через FluidHandler.
2. Create pipes/pumps могут взаимодействовать с баками и двигателями на подуровне.
3. FE-блоки работают и сохраняют энергию на подуровне.
4. Block entities кабины и научных приборов не теряют состояние при движении и сохранении.
5. Разделение ступени создаёт независимые физические секции без потери блоков/данных.
6. После выхода и повторной загрузки мира аппарат имеет ту же идентичность и ресурсы.
7. Клиенты мультиплеера получают одинаковую телеметрию и корректно управляют кабиной.

## Старый VAB

3D-экран Vehicle Assembly Building, его клавиши, команда открытия и клиентский Blockbench-preview удалены в Dev.62. Серверные классы чертежей, сериализации и анализа временно сохранены как внутренняя миграционная база: они не открывают GUI и не являются способом обычного строительства в игровом процессе.


## Modular avionics layer (Dev.79)

The in-world avionics system is no longer restricted to the 3x3x3 Command Capsule. Three independent placeable modules are registered:

- `flight_computer`: persistent power state and nearby compatible telemetry-source discovery.
- `mfd_display`: four selectable instrument pages. Each display locates the nearest powered flight computer in its current Level; the computer locates a compatible command-capsule telemetry source.
- `flight_control_panel`: toggles avionics on a linked legacy command capsule, or behaves as a standalone local panel if no compatible source is present.

All modules use a shared BlockEntity type and a client renderer. The server ticker is guarded against duplicate calls in one world tick and also implements Sable's sublevel actor callback. Discovery is range-limited and does not cross Minecraft Level boundaries. The fallback state is explicit: an MFD reports missing computer/telemetry instead of inventing data.

The current telemetry adapter uses the existing CommandCapsule BlockEntity. The next architecture step is rocket-level telemetry independent of the legacy capsule, enabling unmanned craft to use the same avionics.


## Dev.80 — standalone seat and craft telemetry

The modular computer samples the assembled Sable sublevel directly through `RigidBodyHandle` and `logicalPose`. It provides altitude, linear/angular speed, heading, pitch, roll and ground track without requiring a legacy Command Capsule. The MFD's NAV and ATTITUDE pages consume the computer snapshot; LIFE SUPPORT remains attached to a compatible cabin/life-support source and explicitly reports unavailable data when none exists.

A standalone `pilot_seat` block creates a per-block invisible ArmorStand passenger anchor. Seat anchors are keyed by their source block position, so multiple seats can coexist and each seat removes only its own anchor when broken. ArmorStand is already included in Sable's retained-entity tag.


## Dev.81 — deterministic celestial-system catalogue

`CelestialSystem` contains a deterministic game-scale star system with a star, rocky and habitable planets, gas/ice giants, a dwarf planet and parented moons. Positions are evaluated from world game time with a Newton-solved Kepler eccentric anomaly. Moon positions are the sum of their parent's position and their own local orbit. Distances/periods are normalized gameplay values rather than real astronomical units.

The MFD's fifth page, **SOLAR NAV**, shows a selected body, its type and parent, game-scale orbital radius and period, and live X/Z map coordinates. Shift-right-click on the flight-control panel cycles the linked computer's target; the target ID is persisted in the computer BlockEntity. This is currently navigation/catalogue data only: persistent spacecraft orbit propagation, transfers, actual planet dimensions and landing still belong to later milestones.


## Dev.82 — orbital map display

The modular MFD now has six pages. Page five is the target/orbit data view; page six is a compact top-down 19x5 orbital map. Each celestial body is plotted from the deterministic game-time position, the Sun is marked at the centre, and the selected target is shown with an uppercase marker. Page selection remains ordinary right-click on the MFD; Shift+right-click on the flight-control panel advances the computer's target.


## Dev.83 — craft position overlay

The modular flight computer persists the physical sublevel's X/Z coordinates along with altitude. The MFD solar-navigation page computes a game-scale distance from the craft position to the selected celestial body; the solar map draws the craft as `@`. When no valid physics telemetry exists, the display explicitly reports `RANGE NO LINK` / `SHIP NO LINK`. No synthetic position is substituted.

The celestial map is centred on the current system origin (world X/Z origin in this prototype). The coordinate-origin/spawn anchoring and actual transfer/landing transitions remain future work.


## Dev.84 — standalone life-support unit

The modular avionics network now discovers a nearby `life_support_unit` and makes it available to the linked MFD. The block owns a persistent `LifeSupportSimulation.State`: oxygen reserve, cabin pressure, nearby crew count, power and vent state. Its deterministic pure-Java simulation is independent from Minecraft APIs and has unit tests.

- Right-click opens/closes the vent. While open, pressure decreases; once closed, a powered regulator restores pressure while reserve remains.
- Shift+right-click toggles life-support power. Occupied, unpowered cabins gradually lose pressure.
- Crew in the local craft area consumes oxygen; an empty cabin does not consume crew oxygen.
- MFD page LIFE SUPPORT reads this unit first and falls back to the legacy Command Capsule only when no standalone unit is linked.
- The module's state and discovery position are saved/synchronized through BlockEntity NBT. It ticks in the normal world and through Sable's sublevel actor.

This remains a game-scale abstraction. It does not simulate actual atmospheric chemistry or real-world pressure systems.


## Dev.85 — serviceable oxygen reserve

A consumable `oxygen_cartridge` item refills a linked `life_support_unit` by 50 percentage points, clamped to 100%, and consumes one item outside creative mode. The cartridge can be crafted (iron, copper, redstone and a glass bottle) and is available in the Orbital creative tab. The refill operation is server-side and synchronizes the module state.


## Dev.86 — modular power distribution

A placeable `power_cell` stores 1000 game-scale energy units. The flight computer discovers the nearest cell in the same Level/sublevel and draws a small idle load; display/control modules and life support inherit the computer's cell link. Life support draws a higher load while running its regulator. Consumers enter an offline state if their linked cell is disabled or cannot satisfy the next draw. If no cell is linked, modules retain the standalone/internal-power fallback for compatibility with older builds and early test craft.

Right-click on the cell toggles its output. A consumable `power_cartridge` restores 500 units, clamped to the storage capacity. State and network links are persisted/synchronized through BlockEntity NBT. A pure-Java `PowerStorageSimulation` with tests covers capacity, consumption, disabled output, recharge and invalid inputs.


## Dev.87 — Propulsion engine adapter

A standalone engine_control panel connects to the modular flight computer. The computer discovers AbstractThrusterBlockEntity controller blocks within the current Sable sublevel and reads current/maximum thrust and active-controller count. Liquid fuel values are obtained from the concrete ThrusterBlockEntity implementation, because the abstract base intentionally returns zero for generic fuel accounting.

The panel writes Propulsion digital input only while the computer and panel are powered. Right-click advances 0/25/50/75/100% throttle; Shift-right-click toggles the master arm. Each change is applied immediately. A new or reloaded controller starts SAFE at zero throttle. Removing or powering off the panel resets the digital input and restores Propulsion NORMAL control mode. Propulsion continues to own force, fuel and engine startup simulation.
