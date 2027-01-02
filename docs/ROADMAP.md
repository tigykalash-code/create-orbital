# Create: Orbital — дорожная карта

Целевая платформа: Minecraft 1.21.1, NeoForge 21.1.268, Java 21.

## Зафиксированные решения

- **Никакого 3D-редактора ракет.** VAB удалён в Dev.62 и не возвращается. В Dev.63 добавлена первая игровая командная кабина Orbital: 3×3×3 оболочка из 27 частей с центральным BlockEntity-контроллером; приборы и телеметрия ещё впереди.
- Ракета строится из блоков прямо в игровом мире.
- Блоки соединяются средствами Create / Simulated; физическая сборка выполняется Physics Assembler.
- Физическую основу предоставляет Create Aeronautics / Simulated / Sable. Отдельный физический движок в Orbital не создаётся.
- Командная кабина — собственный блок и интерактивная 3D-панель от первого лица с движущимися приборами и настоящими показаниями.
- Локальная шкала полёта: 1 блок = 1 метр. Орбитальная механика использует физические радиусы, гравитацию и скорости; компактные визуальные модели планет отделены от физических радиусов.
- У каждого небесного тела собственные высота низкой орбиты и профиль атмосферы; давление, нагрев, вход и граница космоса рассчитываются в метрах.
- Межпланетные эпhemerиды остаются сжатыми для ограничения координат Minecraft; отображение орбит кораблей и локальные высоты используют метрическую модель.
- Сервер — источник истины для состояния аппарата, телеметрии, ресурсов, полёта и орбитальных объектов.
- Внешние блоки и capabilities повторно используются, если они действительно работают на движущихся конструкциях.
- Собственные модели и текстуры важных компонентов показываются пользователю до интеграции.

## Этапы

- **Физический метрический масштаб — Dev.185:** физические радиусы планет, 1 м на блок локальной модели, собственные параметры низкой орбиты, скорости и атмосферы для тел. Компактная геометрия поверхностей не масштабируется до реальных планетарных размеров.

1. **Техническая основа — выполнена:** NeoForge MDK, Gradle, Java 21, структура исходников, CI и базовая сборка.
2. **Проверка экосистемы — частично выполнена:** закреплены версии Create, Sable, Aeronautics и Propulsion, проверено разрешение артефактов. Совместный запуск, сохранение и работа блоков внутри физической конструкции остаются обязательными runtime-тестами.
3. **Отказ от VAB — Dev.62:** удалены 3D-экран конструктора, его клавиши, команда открытия и клиентский предпросмотр Blockbench. Серверные алгоритмы анализа/сериализации оставлены временно для повторного использования.
4. **Командная кабина — Dev.63–65:** утверждённая модель Blockbench без крестовидных меток, отдельный предмет и блок, 26 shell-частей + центральный контроллер, геометрические коллизии, рецепт и сохранение UUID аппарата/состояния авионики. Подключение к физическому подуровню и все приборы ещё не готовы.
5. **Каталог реальных компонентов и дизайн моделей:** размеры, точки соединения, масса, назначение, ресурсы и рецепты. Сначала согласовать модели кабин, баков, двигателей, разделителей, парашютов, научных и электрических модулей; до одобрения не интегрировать новые модели.
6. **Базовые блоки ракеты:** командная кабина, корпусные секции, адаптеры диаметра, крепления, межступенчатые отсеки, узлы крепления полезной нагрузки и посадочные опоры.
7. **Ресурсные блоки:** топливные баки, окислитель, трубопроводы, насосы, клапаны, электрические аккумуляторы и распределение FE. Сначала адаптировать Create/Propulsion; собственные баки добавлять там, где нужны ракетные формы или отдельные свойства.
8. **Двигатели:** сначала проверенная связка с Propulsion, затем собственная линейка Orbital: малые и тяжёлые жидкостные, вакуумные, маневровые/RCS и твердотопливные. Тяга применяется через Sable/Aeronautics ровно один раз.
9. **Физическая сборка:** Honey Glue / Super Glue, Physics Assembler и идентификатор аппарата. Проверить массу, центр масс, коллизии, работу block entities, труб, FluidHandler и FE на подуровне.
10. **Командная кабина от первого лица:** интерактивные MFD, NavBall, шкалы, подвижные стрелки, тумблеры и ручки. Первый канал телеметрии Sable появился в Dev.65; теперь подключить снимок к MFD, NavBall и шкалам. Показания всегда брать из серверного состояния, не из тестовых констант.
11. **Предполётная проверка и ступени:** состав аппарата, топливные магистрали, питание, порядок запуска, разделители, независимое существование отделённых секций.
12. **Атмосфера и возвращение:** давление, плотность, сопротивление, нагрев, теплозащита, раскрытие и физическая работа парашютов, посадка.
13. **Полётный компьютер:** ориентация, ручное управление из кабины, throttle, RCS, автопилот, навигационные режимы, телеметрия и аварийные предупреждения.
14. **Орбитальная механика:** высота, скорость, апогей/перигей, орбиты, изменение орбиты, расчёт импульса и узлы манёвров.
15. **Карта солнечной системы:** карта как в KSP, траектории, планирование межпланетных переходов, сближение, захват на орбиту и стыковка.
16. **Планеты и посадки:** атмосферы разных тел, вход, аэроторможение, парашюты, двигательная посадка, поверхность и отдельные измерения.
17. **Электрика, кислород и жизнеобеспечение:** производство/запас энергии, кислород, давление, температура, фильтрация и поддержание условий в кабине/станции, скафандры и EVA.
18. **Научные блоки и исследование:** барометры, термометры, радиационные и атмосферные анализаторы, спектрометры, гравиметры, эксперименты, образцы, лаборатории и научный прогресс.
19. **Инфраструктура:** орбитальные станции, спутники, антенны, связь, стыковочные узлы, базы и роверы.
20. **Мультиплеер, оптимизация и релиз:** синхронизация аппаратов, сохранение/перезагрузка мира, защита от дублирования состояния, профилирование больших конструкций и выпуск 1.0.0.

## Правило готовности этапа

Этап не считается завершённым по наличию интерфейса или класса. Нужен работающий игровой сценарий и проверки:

- dedicated server и обычный клиент;
- сборка и разборка физической конструкции;
- сохранение и повторная загрузка мира;
- корректные ресурсы и телеметрия;
- синхронизация в мультиплеере;
- автоматические тесты расчётов и граничных условий.

Порядок разработки внутри этапов может уточняться после проверки API и реального поведения pinned-версий модов. Непроверенные интеграции нельзя выдавать за готовые.


## Modular rocket roadmap

### Dev.79 — avionics modules
- [x] Placeable flight computer, MFD and flight-control panel.
- [x] MFD pages for navigation, life support, attitude and system status.
- [x] Local discovery of a powered computer and compatible command-capsule telemetry source.
- [x] Creative tab, blockstates, cube models and language names.

### Next milestones
- [ ] Independent pilot-seat and multi-seat cockpit blocks.
- [ ] Rocket-level telemetry provider that does not require the legacy command capsule.
- [ ] Dedicated sensors and power distribution.
- [ ] Fuel, engine, staging and tank adapters for installed Create ecosystem mods.
- [ ] Build validation on the assembled physical craft (no separate VAB).
- [ ] Persistent celestial-system data, orbital states, transfers, landing zones and exploration progression.
- [ ] Destination environments and planetary infrastructure.


### Dev.80 — independent cockpit pieces
- [x] Standalone pilot seat block with its own passenger anchor.
- [x] Computer reads physical craft pose and velocities directly from Sable.
- [x] Navigation and attitude MFD pages no longer require a Command Capsule.
- [x] Keep life-support data explicitly linked to a compatible cabin source.


### Dev.81 — celestial catalogue and solar navigation
- [x] Deterministic game-scale catalogue of star, planets, dwarf planet and moons.
- [x] Elliptical orbital positions evaluated from world game time.
- [x] Child moons inherit their parent planet's position.
- [x] Fifth MFD page with target, orbit, period and current map coordinates.
- [x] Shift-right-click flight-control panel cycles the navigation target.
- [x] Unit tests for catalogue, orbital period, parented moons and target cycling.

### Remaining planetary milestones
- [ ] Persistent orbit state for assembled spacecraft and orbital transfers.
- [ ] Interplanetary navigation, encounter and transfer planning gameplay.
- [ ] Real in-game celestial map and target tracking.
- [ ] Planetary surface dimensions, biomes, resources and landing zones.
- [ ] Surface exploration, launch sites and orbital infrastructure.


### Dev.82 — solar map display
- [x] Add a compact top-down map to the MFD.
- [x] Plot current orbital positions for planets and parented moons.
- [x] Highlight the selected navigation target.
- [x] Add an automated test for MFD solar-map output.


### Dev.83 — craft-aware celestial navigation
- [x] Persist physical rocket X/Z position in the modular flight computer.
- [x] Show game-scale range to the selected body on Solar Nav.
- [x] Plot the active craft marker on Solar Map.
- [x] Keep no-telemetry states explicit and test them independently.


### Dev.84 — standalone life support
- [x] Dedicated placeable life-support unit block.
- [x] Powered regulator, vent valve, crew oxygen drain and pressure recovery/decay.
- [x] Automatic discovery by the flight computer and MFD LIFE SUPPORT page.
- [x] Persistent/synchronized module state and alert levels.
- [x] Unit tests for oxygen usage, venting, recovery, depleted reserve and alert thresholds.

### Next resource-system milestones
- [ ] Replaceable oxygen cartridge / refill interaction.
- [ ] Battery power distribution for avionics and life support.
- [ ] Shared craft-level module registry, independent of legacy capsule.


### Dev.85 — oxygen cartridge
- [x] Consumable 50% oxygen cartridge with 100% cap.
- [x] Crafting recipe and dedicated item icon.
- [x] Server-side refill and stack consumption.
- [ ] Later: connect larger refill canisters / depot service points to planetary infrastructure.


### Dev.86 — power storage and distribution
- [x] Standalone rechargeable power-cell block.
- [x] Automatic computer discovery and module-level power distribution.
- [x] Energy draw for computer, MFD/control and life-support consumers.
- [x] Offline display state when a connected cell is disabled or depleted.
- [x] Consumable 50% power cartridge, crafting recipes and custom textures.
- [x] Unit tests for energy capacity, consumption, recharge and output state.

### Next propulsion and vehicle milestones
- [ ] Common rocket subsystem registry for engines, tanks, seats and avionics.
- [ ] Fuel/engine adapters for the installed Create Propulsion and Aeronautics versions.
- [ ] Engine control, ignition, throttle and stage sequencing through the flight computer.
- [ ] Persistent spacecraft orbit propagation, orbital transfers, docking and landing.


### Dev.87 — Propulsion engine control
- [x] Dedicated engine-control panel, recipe and custom front texture.
- [x] Compile against the pinned Create Propulsion: Simulated API and declare its runtime dependency.
- [x] Discover thruster controller BlockEntities on the same Sable sublevel.
- [x] Master ARM/SAFE and 25% throttle steps through Propulsion digital input.
- [x] Display active engine count, actual/max thrust and summed liquid fuel.
- [x] Start/reload in SAFE and return disconnected engines to NORMAL control mode.
- [x] Unit tests for throttle, arm state and power/link interlocks.

### Next: tanks and staging
- [ ] Placeable Orbital propellant tanks with Create pipe compatibility.
- [ ] Fuel-transfer adapters to Propulsion liquid-thruster tanks.
- [ ] Stage groups, separation couplers and sequenced staging controls.


### Dev.151 — atmospheric heating telemetry
- [x] Shared atmospheric density ratio for every celestial body.
- [x] Sable physics-step heating based on craft speed and atmospheric density.
- [x] Radiative/convective cooling and vacuum cooling behavior.
- [x] Persist hull temperature, peak temperature and net heating rate on the flight computer.
- [x] ENVIRONMENT MFD thermal status and warning levels.
- [x] Unit tests for atmospheric density, re-entry heating, cooling and invalid inputs.
- [ ] Thermal protection block, ablation resource and structural heat damage (separate model approval required).


### Dev.152 — thermal test correction
- [x] Separate zero-density/no-heating assertion from the independent vacuum-cooling test.


### Dev.153 — thermal telemetry sync
- [x] Send the initial thermal telemetry snapshot immediately after load/initialization, then throttle regular updates.


### Dev.154 — spacecraft orbital plane telemetry
- [x] Calculate inclination from the measured angular-momentum vector.
- [x] Display and persist orbit inclination on SHIP ORBIT MFD.
- [x] Test equatorial, inclined and retrograde orbit planes.
- [ ] Ascending node / argument of periapsis and interactive plane-change manoeuvre planning.


## Dev.155 — atmospheric return and thermal protection
- [x] Atmospheric entry flame/smoke particles scaled by local density and speed.
- [x] Leading exposed hull blocks accumulate heat exposure and break without protection.
- [x] Dedicated thermal shield block and material tag for Copycats+ copycat materials.
- [x] Optional Copycats integration through the public getMaterial() method.
- [x] Environment MFD reports exposed/protected hull blocks and parachute deployment.
- [x] Deployable parachute module applies density/speed-scaled drag through Sable.
- [x] Unit tests for thermal exposure, destruction thresholds, parachute drag and entry effects.
- [ ] Parachute canopy 3D model (preview and approval before integration).
- [ ] In-game validation across hull geometries and Copycats material variants.


### Dev.156 — atmosphere and visual re-entry
- [x] Evaluate heating on every exposed airflow-facing face; include underside and oblique incidence.
- [x] Protect Copycats only when their selected block material matches the thermal material tag.
- [x] Separate atmospheric pressure from mass density and correct density using local temperature.
- [x] Apply thermal-shield surface coverage to the hull heating model.
- [x] Add a dedicated THERMAL MFD page and synchronize its persistent state.
- [x] Add client plasma/smoke effects on actual exposed craft faces.
- [x] Add a density-gated sonic shockwave and particle canopy for deployed parachutes.
- [x] Add automated tests for incidence, atmosphere temperature correction and shield coverage.
- [ ] Validate hull destruction, canopy drag, Copycats materials and effects in an actual game session.
- [ ] Approve and integrate the final parachute canopy model.


### Dev.157 — complete osculating elements and plane-change planning
- [x] Calculate and persist RAAN, argument of periapsis and true anomaly from measured craft state.
- [x] Display all angular orbital elements on SHIP ORBIT MFD.
- [x] Use stable conventions for circular/equatorial orbital degeneracies.
- [x] Add inclination-only plane-change Δv estimate to TRANSFER PLAN MFD.
- [x] Add unit tests for inclined eccentric orbits, circular orbits and plane-change impulses.
- [ ] Add longitude of ascending node to the celestial catalogue and solve transfer nodes / burn timing.
- [ ] Validate orbit telemetry and plane changes in a real multiplayer flight.


### Dev.158 — orbital node geometry
- [x] Add ascending-node longitude to celestial-body definitions.
- [x] Apply node rotation to every body's orbital ephemeris.
- [x] Calculate full 3D orbital-plane normals and plane separation.
- [x] Upgrade plane-change estimates to use inclination and node longitude.
- [x] Display node longitude in the orbital profile.
- [x] Add regression tests for node rotation and 3D plane differences.
- [ ] Compute transfer-node intersections and an actual timed plane-change maneuver.


### Dev.159 — nested orbital frames
- [x] Transform moon/satellite ephemerides through parent orbital frames.
- [x] Transform global plane normals through the same frame chain.
- [x] Use global 3D normals for parent-child plane-change estimates.
- [x] Add tests for moon-relative position and orbital-plane orthogonality.
- [ ] Introduce a dedicated deep-space coordinate frame and dimension transitions so physical planets can move without relocating voxel terrain every tick.


### Dev.160 — ablative shields and parachute stress
- [x] Add slower per-block ablation to dedicated thermal tiles and tagged Copycat materials.
- [x] Persist per-tile wear and report worn/lost tiles in the THERMAL MFD page.
- [x] Break failed tiles and expose the structure behind them on subsequent scans.
- [x] Add parachute dynamic-pressure failure and canopy tear behavior.
- [x] Add tests for shield wear and parachute stress envelopes.
- [ ] Tune shield life and safe deployment envelopes with in-game atmospheric return tests.


### Dev.161 — deep-space coordinate-frame foundation
- [x] Register a void deep-space dimension and dimension type.
- [x] Add reversible surface-anchor / moving-ephemeris position transforms.
- [x] Include planetary orbital velocity when translating vessel inertial velocity.
- [x] Add an optional Dimensional Sable 1.1.x reflection bridge for Sable ship transfer.
- [x] Report the current frame on the ENVIRONMENT MFD.
- [x] Add unit tests for round-trip frame transforms and nested moon velocities.
- [ ] Wire automatic ascent/descent transitions through the dimensional warp API.
- [ ] Apply dynamic ephemeris gravity and atmospheric forces in deep space.
- [ ] Render moving planetary bodies in the deep-space sky.


### Dev.162 — inertial deep-space physics and connected ship transfers
- [x] Apply current nested celestial ephemerides to deep-space gravity sources.
- [x] Calculate orbital elements, altitude, atmosphere and drag using the moving planet frame.
- [x] Queue dimension warps for the end of the server tick, outside Sable actor iteration.
- [x] Use Dimensional Sable's public connected-group warper and preserve all Sable sublevel UUIDs.
- [x] Add/subtract the selected planet's inertial orbital velocity for outbound/return transitions.
- [x] Defer landing-site generation until a returned ship is in the surface dimension.
- [x] Add a regression test for parent + satellite inertial velocity composition.
- [ ] In-game validation with Dimensional Sable 1.1.x, including passengers, joined modules and multiplayer.
- [ ] Add visible moving planet/satellite billboards in the deep-space sky.


### Dev.163 — frame-aware map ephemeris
- [x] Pin surface maps to the epoch used by generated voxel terrain.
- [x] Use live ephemeris time for solar navigation/maps in the inertial deep-space dimension.
- [x] Keep the displayed ship marker tied to current physical telemetry.
- [x] Add map-time selection regression tests for both coordinate frames.


### Dev.164 — graphical solar map and staging blocks
- [x] Reuse existing ephemeris, coordinate frames and transfer planner for a vector solar map.
- [x] Render planetary markers, orbit traces, ship marker and a planned transfer arc on the Solar Map MFD page.
- [x] Restyle the existing thermal shield block as obsidian without duplicating the thermal system.
- [x] Add a redstone-triggered stage separator block and recipe.
- [ ] Add planets and stars to the actual deep-space sky.
- [ ] Add timed ascending/descending-node burn markers and manoeuvre scheduling.
- [ ] Validate the map, separator activation and physical-stage splitting in game.
- [ ] Preview the existing Blockbench stage separator model for approval before integrating it.


### Dev.165 — resource integration fix
- [x] Add stage separator and obsidian shield names through the existing translation-merge task.
- [x] Remove the duplicate source locale file so resource processing and sourcesJar remain deterministic.

### Dev.166 — dynamic celestial sky
- [x] Render a starfield in the deep-space dimension.
- [x] Render procedural planetary discs at ephemeris positions.
- [x] Use the shared saved solar-system origin and surface/inertial map-time rules.
- [x] Fade the sky according to the existing atmospheric pressure model.
- [ ] Test camera orientation, planet scale, and visual transitions in a live client.
- [ ] Add detailed surface textures, cloud layers, and atmospheric scattering.
### Dev.167 — timed maneuver nodes
- [x] Predict next ascending and descending node crossings from Kepler's equation.
- [x] Calculate plane-change impulse estimates at each node.
- [x] Display node ETA and ideal delta-v in the transfer-plan MFD.
- [x] Add tests for inclined circular/elliptical, coplanar and open trajectories.
- [ ] Extend node targeting to selectable body planes and draw AN/DN markers on the graphical map.
### Dev.168 — local orbit inset
- [x] Draw a local orbit ellipse from the vessel's actual orbital elements.
- [x] Mark the vessel, ascending node and descending node.
- [x] Display the next AN/DN countdowns on the graphical Solar Map.
- [ ] Add selectable reference planes and guided ignition at the chosen node.

## Dev.171 — independent cockpit map and atmosphere-qualified orbits

- Added an independent full-screen KSP-inspired navigation map opened with **M** while the player is seated in the pilot seat. It does not require an MFD display block or a selected Solar Map page.
- Added clickable planet/moon markers, target cycling, zoom, transfer trajectory preview, vessel marker, local orbital ellipse, AN/DN node selection, and a server-authoritative maneuver editor for prograde, normal and radial impulses.
- Scheduled node impulses wait for the selected AN/DN crossing, then use the existing Sable rigid-body, engine alignment and measured-thrust pipeline. No teleportation or position snapping is used.
- The celestial sky state is now refreshed from the occupied cockpit computer on the client tick, independently of block-entity rendering. This removes the requirement to have the MFD in view to keep planetary sky visuals alive.
- Atmospheric transition altitude is derived from the shared 0.01 kPa pressure threshold. Launch-height requirements and stable-orbit periapsis qualification now account for thick atmospheres; satellite orbit slots use the same body-specific orbital height.
- Added automated tests for atmosphere boundary pressure and body-specific launch height.
- Added Gradle validation that the pinned Dimensional Sable artifact contains NeoForge metadata declaring `dimensional_sable`, to catch wrong-loader or malformed files before a development build is published.
- Live in-game verification of the new screen, sky rendering, planet selection, maneuver burns, and complete startup with the user's local mod profile remains required.


## Dev.172 — correct Dimensional Sable runtime identifier

- Corrected the required NeoForge dependency ID from the mistaken `dimensionalsable` to the actual published mod ID `dimensional_sable`.
- Updated the reflection bridge's runtime detection and startup integration status to use the same ID; the Java package name `dev.egg.dimensionalsable` remains unchanged because it is the published API package.
- Corrected the Gradle compatibility-artifact check to verify the exact ID in the published NeoForge metadata.
- Improved pilot-seat lookup: the server validates the persistent seat marker and exact block position, while the client resolves the nearby seat block from the synchronized passenger anchor.
- The user's uploaded startup log showed the mod file was present but rejected because Create: Orbital requested the wrong mod ID. With this correction, the existing NeoForge Dimensional Sable 1.1.0 jar should satisfy the required dependency.
- Live client launch, M-key map operation, planet selection, and actual maneuver burns still need testing in the full profile.


## Dev.173 — surface biomes and dynamic planetary weather

- Added deterministic spherical biome regions for Terra, Mars, Luna, Venus, Io, Titan, Mercury and the major icy moons.
- New planetary surface generation uses distinct region palettes: polar caps, red dunes, iron ridges, basalt plains, lunar maria, volcanic plateaus, sulfur basins, methane plains, organic dunes and fractured ice.
- Added deterministic 24,000-tick weather cycles with dust storms on Mars, acid storms and heat gales on Venus, methane haze/rain on Titan, plus cloud/rain/snow states for Terra profiles.
- Planetary EVA status now reports the local biome, weather, wind and effective temperature; dust/acid storms and methane haze produce visible ambient particles.
- The independent cockpit map now uses the solar-system epoch shared with the generated surface and starts its transfer preview from the measured ship position when telemetry is available.
- Added unit tests for biome classification, weather determinism, vacuum regions and weather-cycle variation.
- Existing planets already generated in older saves retain their previous block palette until regenerated; biome/weather classification and EVA reports work on existing generated bodies.
- In-game visual verification of the new surface palettes, weather particles, and map controls remains required.


## Dev.174 — weather-cycle compile correction

- Corrected the polar-snow branch in the Terra weather switch expression so the new planetary weather system compiles cleanly.


## Dev.175 — station docking port and physical rover control

- Added a dedicated docking-port avionics module. It is a separate docking node, not a duplicate flight computer, and participates in the existing Sable rendezvous search and fixed-constraint docking/undocking workflow.
- A station can be assembled as a normal Sable physical sublevel, fitted with a docking port, power/life-support modules and a flight computer as needed. A rocket with its own flight computer can dock to the station's port.
- Added a rover drive controller module for player-built Sable vehicles. The pilot seat sends bounded W/S throttle and A/D steering inputs to the server; the Sable physics tick applies linear and angular impulses to the assembled rigid body.
- Rover input is authenticated by the server against a nearby pilot seat and rover controller, clamped to [-1, 1], and automatically cleared when input keep-alives stop. It does not run the rocket ascent/flight simulation.
- Added a compact translucent cockpit-map overlay with two rows of controls so the map behaves like an in-flight navigation window rather than an opaque full-screen replacement.
- Added block models using vanilla metal/observer textures, recipes, translations and unit tests for rover impulse limits.
- The rover controller drives the complete Sable assembly; dedicated wheel suspension, terrain-following and rover-specific wheels are still not implemented. Satellites are persistent deployed structures, but their continuous visual orbital motion and live in-world tracking are still a separate remaining task.
- Live in-game verification of station docking, rover steering, map overlay behavior and multiplayer input still remains necessary.



## Dev.176 — live celestial sky and calculated cockpit transfer overlay

- Reworked the cockpit navigation display into a smaller translucent in-flight overlay; M still opens it from the pilot seat, without requiring a visible MFD.
- Added mouse-wheel zoom over the solar map and retained planet selection, target tracking, local orbit inset, and server-authoritative maneuver editing.
- Replaced the decorative quadratic interplanetary route with a sampled half-ellipse matching the game's game-scale Hohmann transfer plan. Local moon/parent rendezvous routes retain their own local arc.
- Increased the minimum apparent size of remote planets and moons so distant bodies no longer collapse to sub-pixel discs.
- The planetary sky now follows live ephemeris time in surface dimensions while counter-moving the sky origin to keep generated terrain fixed.
- Added unit tests for interplanetary/local route endpoints, finite samples, and invalid routes.
- Live client verification of the M-key interaction, Xaero keybinding coexistence, sky appearance, route rendering, and scheduled engine burns remains required.



## Dev.177 — surface-frame sky alignment and atmospheric planet rims

- Added vertical as well as horizontal ephemeris compensation for the sky in surface dimensions. The local planet surface remains at its saved world coordinates while inclined orbital motion is shown relative to the player's current body.
- Added thin, body-coloured atmospheric rims for bodies with an atmosphere to distinguish Terra, Venus, Mars, Titan and the giant planets in the sky.
- Aligned the cockpit map's action buttons with the compact overlay's actual bottom edge so the second row stays inside the panel at low resolutions.
- Client testing is still required to tune apparent body scale, atmospheric rim opacity, and the map overlay with the user's Xaero configuration.



## Dev.178 — selectable AN/DN reference planes

- Maneuver-node intersections now support arbitrary three-dimensional reference-plane normals, not only the fixed XZ/ecliptic plane.
- The body selected as the transfer target also becomes the AN/DN reference plane. The cockpit map explicitly shows the active plane.
- The server-side maneuver scheduler uses the exact same selected reference plane as the cockpit display, so predicted node times, displayed Δv and burn scheduling stay consistent.
- Added regression coverage for node geometry and plane-change estimates against a strongly inclined planetary plane.
- The node solver still uses ideal instantaneous impulses; engine thrust duration and guidance remain controlled by the existing rigid-body burn pipeline.


## Dev.179 — KSP-inspired interactive map and maneuver planner

- Replaced the coarse five-step map zoom with a continuous map camera. Scroll-wheel zoom is anchored under the cursor; left- or right-drag pans the map freely, and camera focus can be reset to the whole system or the current vessel.
- Expanded the navigational canvas with planetary and lunar ephemerides, orbit tracks, vessel position, target transfer preview, ascending/descending node markers, and an orbital camera grid.
- Added measured-orbit and post-impulse orbit traces. The preview builds a state vector from the current osculating elements, applies the draft prograde/normal/radial impulse, and uses the shared orbital mechanics solver to render the resulting bound ellipse or open hyperbolic path.
- Added a persistent list of up to eight maneuver nodes per rocket. Each node stores AN/DN selection and its three Δv components; nodes can be created, selected, edited, removed, queued and executed sequentially.
- Maneuver nodes are saved in the flight-computer block entity and synchronized to clients. Each queued node is re-evaluated against the latest measured orbit when promoted; physical engine alignment and measured thrust remain required for execution.
- Added tests for prograde orbit raising, normal/radial impulses, and open hyperbolic escape previews.
- The map's layout and visual language are original to Create: Orbital; it adopts the free-camera, zoom, orbit plotting and maneuver-planning workflow familiar from orbital sandbox simulators rather than reproducing their protected artwork or exact interface assets.
- Live visual/gameplay checks with the user's full mod profile are still required.


## Dev.180 — hyperbolic orbit preview correction

- Corrected the predicted-conic validator to accept finite hyperbolic orbital elements even though their apoapsis and period are mathematically unbounded.
- The visual orbit preview now accepts either bound ellipses or open hyperbolic escape paths using the same conic validity test used by the sampler.
- The Dev.179 CI run compiled the mod but one regression test exposed this validator mismatch; this patch resolves that specific failure.


## Dev.181 — direct mouse map controls

- Planet selection is deferred until mouse release. A short left click selects a planet; dragging with either mouse button pans the map, including when the drag begins on a planet marker.
- The current ship track now accepts finite elliptic and hyperbolic conics. Escaping ships therefore retain a plotted open trajectory instead of losing the trace because apoapsis and period are infinite.
- Added a regression test that verifies elliptic and hyperbolic conics are both accepted by the map renderer.


## Dev.182 — three-dimensional orbital-map camera

- Added yaw and pitch to map projection so inclined and vertically separated trajectories are visible in a tilted three-dimensional orbital view.
- Left-button drag pans in the camera plane; right-button drag rotates the view; mouse-wheel zoom remains anchored beneath the cursor.
- Added A/D and W/S fine camera controls. HOME resets the solar-system view and F focuses the vessel.
- Improved click/drag discrimination so small hand jitter does not prevent planet selection.


## Dev.183 — corrected tilted-camera panning

- Corrected the camera-plane pan vector so dragging moves the map with the cursor in both horizontal and vertical directions, including while the view is pitched and yawed.
- Keeps zoom-under-cursor and planet selection consistent after rotating the 3D map.
