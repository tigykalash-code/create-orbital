# Каталог и команды ракетных компонентов

Текущий прототип: 0.1.0-dev.7.

## Важное уточнение

Каталог разделяет собственные Orbital-компоненты и внешние блоки. Внешние блоки сохраняются в чертеже по их полному registry ID и используют свои штатные модели/текстуры — мы их не копируем.

## Внешние компоненты из текущей сборки

| Короткое имя команды | Registry ID | Роль |
|---|---|---|
| `create_fluid_tank` | `create:fluid_tank` | Жидкостный бак Create |
| `propulsion_fluid_tank` | `createpropulsion:platinum_fluid_tank` | Бак Propulsion |
| `propulsion_fluid_vessel` | `createpropulsion:platinum_fluid_vessel` | Резервуар Propulsion |
| `propulsion_thruster` | `createpropulsion:thruster` | Жидкостный двигатель |
| `propulsion_vector_thruster` | `createpropulsion:vector_thruster` | Векторный двигатель |
| `propulsion_liquid_vector_thruster` | `createpropulsion:liquid_vector_thruster` | Жидкостный векторный двигатель |
| `propulsion_ion_thruster` | `createpropulsion:ion_thruster` | Ионный двигатель |
| `propulsion_solid_fuel_thruster` | `createpropulsion:solid_fuel_thruster` | Твердотопливный двигатель |
| `propulsion_rcs_thruster` | `createpropulsion:rcs_thruster` | Система ориентации |
| `propulsion_single_rcs_thruster` | `createpropulsion:single_rcs_thruster` | Малый RCS |

Внешние резервуары имеют динамическую ёмкость: значение запрашивается из FluidHandler capability. В каталоге для них не задаётся выдуманный фиксированный объём. Propulsion RCS помечается как система ориентации, а не как основной двигатель.

## Собственные Orbital-компоненты

| Короткое имя | Роль |
|---|---|
| `command_module` | Своя кабина, дисплеи, приборы и полётный компьютер |
| `structural_fuselage` | Логическая роль корпуса; физически можно использовать Create casings, Copycats+ и обычные блоки |
| `decoupler` | Собственный блок, если механика отделения не покрывается штатной системой |
| `payload_bay` | Специализированный модуль полезной нагрузки |
| `landing_gear` | Собственные опоры после проверки блоков Aeronautics |

## Как работает считывание жидкости

Orbital использует универсальную NeoForge `Capabilities.FluidHandler.BLOCK`, а не внутренние классы Create/Propulsion. Один вызов считывает capability по одной позиции блока и получает список отсеков, Fluid ID, текущий объём и вместимость.

У многоблочного Create Tank capability контроллера уже отражает общую ёмкость резервуара. Поэтому один и тот же многоблочный бак нужно включать в расчёт один раз — не суммировать каждую его секцию.

Для проверки в игре доступна команда:

`/orbital tank <x> <y> <z>`

Она выводит жидкости, объём и вместимость FluidHandler по выбранной загруженной позиции.

## Команды чертежей

- `/orbital parts` — показать доступные компоненты.
- `/orbital blueprint create <name>` — создать чертёж.
- `/orbital blueprint list` — вывести свои чертежи.
- `/orbital blueprint info <uuid>` — посмотреть состав и расчёты чертежа.
- `/orbital blueprint add <uuid> <component> <x> <y> <z> <facing> <stage>` — добавить компонент по короткому имени из каталога.
- `/orbital blueprint validate <uuid>` — проверить чертёж.
- `/orbital blueprint delete <uuid>` — удалить свой чертёж.

Направления: `north`, `south`, `east`, `west`, `up`, `down`.
Команды пока являются прототипом редактора. Графический ангар, визуальное размещение и физическая сборка через Physical Assembler будут сделаны отдельно.

## Модели и текстуры

Собственная командная кабина получит отдельную Blockbench-модель и оригинальные текстуры. Её геометрия будет показана пользователю до добавления в мод. Внешние блоки Create и Propulsion используют штатные модели и текстуры.
