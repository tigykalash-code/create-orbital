# Create: Orbital — Stage 2 compatibility matrix

**Target:** Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21

The first integration baseline is pinned to exact published files. CI resolves these exact files through Modrinth Maven and builds the mod. The user confirmed that the NeoForge 21.1.268 client starts, the mod list is correct, a new world can be created, Create/Aeronautics load, and the world can be saved and reopened. A dedicated-server test and a real Physical Assembler structure persistence test remain open.

## Pinned baseline

| Mod | Selected release | Platform | Modrinth artifact |
|---|---:|---|---|
| Create | 6.0.10+mc1.21.1 | NeoForge | `maven.modrinth:LNytGWDc:UjX6dr61` |
| Sable | 2.0.7+mc1.21.1 | NeoForge | `maven.modrinth:T9PomCSv:vmXpTRHT` |
| Dimensional Sable | 1.1.0 | NeoForge | `maven.modrinth:Iq9c4mLa:qU6WVBqC` |
| Create Aeronautics | 1.3.3+mc1.21.1 | NeoForge | `maven.modrinth:oWaK0Q19:demX2roU` |
| Create Propulsion: Simulated | 2.1 | NeoForge | `maven.modrinth:ApkoHNO9:wejNGLcX` |

All five selected releases are listed for Minecraft 1.21.1 and NeoForge. Create Aeronautics requires Create 6.0.10 or newer and Sable in the `[2.0.0, 3.0.0)` range; Sable 2.0.7 is inside that range. Propulsion: Simulated 2.1 is listed as a NeoForge 1.21.1 build. Dimensional Sable 1.1.0 is the pinned NeoForge release for Minecraft 1.21.1 and depends on Sable; the pinned Sable 2.0.7 satisfies the selected stack.

## Automated verification

GitHub Actions run [52654586600](https://github.com/tigykalash-code/create-orbital/actions/runs/52654586600) completed successfully after targeting NeoForge 21.1.268. All CI steps passed and the development JAR artifact was uploaded.

GitHub Actions run [52648624656](https://github.com/tigykalash-code/create-orbital/actions/runs/52648624656) completed successfully on 2026-12-30.

The previous `verifyCompatibilityArtifacts` run resolved the original four non-empty files. The updated task now requires five and additionally resolves `maven.modrinth:Iq9c4mLa:qU6WVBqC` (Dimensional Sable 1.1.0).

- `LNytGWDc-UjX6dr61.jar` — 19,123,767 bytes
- `T9PomCSv-vmXpTRHT.jar` — 13,035,732 bytes
- `oWaK0Q19-demX2roU.jar` — 33,133,981 bytes
- `ApkoHNO9-wejNGLcX.jar` — 2,185,379 bytes

The same run completed the Create: Orbital Gradle build and uploaded its development JAR. This verifies artifact availability and our build; it does not replace the live client/server smoke test below.

## Source-level integration findings

### Create Aeronautics / Simulated

The inspected Simulated source contains `dev.simulated_team.simulated.index.SimBlockMovementChecks`, with public registration hooks:

- `registerAttachedCheck(...)` lets a custom block describe whether it is attached to a neighboring block for assembly.
- `registerAdditionalBlocks(...)` lets a custom block add connected positions to Simulated's assembly search.

These are the first extension points to validate against the pinned release when adding rocket-part blocks. The intended route remains the normal Physical Assembler flow. We should not copy or call internal assembly implementation classes such as `SimAssemblyHelper`, nor subclass the Physical Assembler block entity.

### Sable

Sable remains the physics owner for moving block structures. Orbital gameplay code should store vehicle-specific state separately and attach it to the resulting physical structure through supported Sable/Aeronautics extension points. It must not create a second block-physics engine.

### Create Propulsion: Simulated

The selected 2.1 release is explicitly the NeoForge 1.21.1 port with Sable/Aeronautics support. The upstream source tree exposes a thruster system with fluid-backed fuel behavior and a Sable force adapter. That is the intended basis for in-game thrust; the mod should not independently push the physical structure with a second physics implementation.

The current upstream source tree may be newer than the pinned 2.1 release. Exact class and method signatures, plus the liquid-fuel datapack schema, must be checked against the 2.1 artifact before writing an adapter or adding fuel data. Do not bind gameplay code to an unverified signature.

### Required runtime integration detection

Create: Orbital logs the detected state of the Create physics and space-transfer stack at startup:

- `create`, `sable`, `createpropulsion`, and `dimensional_sable` are declared as required NeoForge dependencies.
- `simulated` and `aeronautics` are checked as part of the active physical-assembly integration.
- `copycats` remains optional; thermal-shield material compatibility falls back to Orbital's own blocks when Copycats+ is absent.

NeoForge now refuses to start Create: Orbital when Dimensional Sable 1.1.0 or another declared required dependency is missing. The Java bridge uses reflection to avoid compile-time linkage to Dimensional Sable internals, but cross-dimension ship transfer is no longer an optional feature.

**Important local-profile check:** the launcher log may say that a file named `dimensional_sable-1.1.0.jar` was found even when NeoForge does not register it as a mod. The mod must appear in the actual `Mod List` as `Dimensional Sable 1.1.0 (dimensional_sable)`. If the log says `Actual version: [MISSING]`, remove that local JAR and install the NeoForge 1.21.1 file from the pinned Modrinth release; do not change the required dependency to optional. CI now inspects the pinned artifact's `META-INF/neoforge.mods.toml` for the exact mod ID.

## Remaining Stage 2 tests

- Launch a clean NeoForge 1.21.1 client with all five pinned mods installed.
- Launch a dedicated server with the same mod set.
- Verify that the Physical Assembler can create a Sable/Aeronautics structure.
- Save the world, exit, reload, and confirm that the structure remains intact.
- Verify that Propulsion blocks load and their fluid tanks remain functional.
- Confirm that the combined five-mod stack reports no missing or conflicting dependencies.
- Record API packages/classes from the pinned versions before writing adapter code.

Stage 2 is not complete until these runtime checks have been performed.

## Source references

- [Create 6.0.10 release](https://modrinth.com/mod/create/version/UjX6dr61)
- [Sable 2.0.7 release](https://modrinth.com/mod/sable/version/2.0.7%2Bmc1.21.1)
- [Sable 2.0.7 NeoForge source tag](https://github.com/ryanhcode/sable/releases/tag/mc1.21.1-2.0.7-neoforge)
- [Create Aeronautics 1.3.3 release](https://modrinth.com/mod/oWaK0Q19/version/1.3.3%2Bmc1.21.1)
- [Create Propulsion: Simulated 2.1 release](https://modrinth.com/mod/create-propulsion-simulated/version/wejNGLcX)
- [Create Aeronautics / Simulated source](https://github.com/Creators-of-Aeronautics/Simulated-Project)
- [Create Propulsion: Simulated source](https://github.com/Propulsion-Team/create-propulsion-simulated)


## Дополнительные интеграции из тестового профиля

- **Create Fluid Tank:** стандартный block ID `create:fluid_tank`. Его block entity предоставляет NeoForge `Capabilities.FluidHandler.BLOCK` и поддерживает многоблочную ёмкость. Используем capability для чтения жидкости/объёма и Create pipes/pumps для заправки. Create также регистрирует tank movement/mounted-storage поведение, но совместимость именно с Aeronautics/Sable Physical Assembler остаётся отдельным обязательным тестом.
- **Create Propulsion: Simulated:** существующие block IDs включают `createpropulsion:thruster`, `createpropulsion:vector_thruster`, `createpropulsion:liquid_vector_thruster`, `createpropulsion:ion_thruster`, `createpropulsion:rcs_thruster`, `createpropulsion:single_rcs_thruster` и `createpropulsion:solid_fuel_thruster`. Они интегрируются с Sable; Orbital не добавляет вторую физику тяги. Registry IDs и сигнатуры ещё сверяются с pinned JAR 2.1 до прямого кодового подключения.
- **Create Propulsion fuel data:** жидкости должны быть явно объявлены записями `data/<namespace>/thruster_fuels/<path>.json`; неизвестная жидкость не становится топливом автоматически. Для записи можно указать `required_mod`. В source Propulsion уже присутствуют профили `createdieselgenerators:diesel` и `createdieselgenerators:biodiesel`.
- **Create Crafts & Additions:** имеет Electric Motor, Alternator, соединители/провода, Accumulator и Portable Energy Interface. Эту FE-инфраструктуру используем для питания Ion Thruster и будущих космических систем.
- **Create Diesel Generators:** используем существующую переработку и генерацию топлива; отдельный дубликат нефтепереработки в Orbital не нужен.

### Проверка на физической конструкции

Наличие capability в блоке в обычном мире не доказывает, что она сохранится после сборки в Aeronautics/Sable. Отдельно проверяем:
1. Create Tank остаётся доступен после сборки и перемещения.
2. Create pipes/pumps могут заправить Propulsion thruster на физической конструкции.
3. Топливо и содержимое баков переживают save/reload.
4. Ion Thruster получает FE от C&A на физической конструкции.
5. Без необязательного аддона соответствующая функция отключается, а мод продолжает загружаться.

Source references:
- [Create FluidTankBlockEntity](https://github.com/Creators-of-Create/Create/blob/mc1.21.1/dev/src/main/java/com/simibubi/create/content/fluids/tank/FluidTankBlockEntity.java)
- [Create block registrations](https://github.com/Creators-of-Create/Create/blob/mc1.21.1/dev/src/main/java/com/simibubi/create/AllBlocks.java)
- [Propulsion source and fuel datapack schema](https://github.com/Propulsion-Team/create-propulsion-simulated)
- [C&A content](https://modrinth.com/mod/createaddition)


## Проверено по исходникам блоков

- Create `create:fluid_tank` регистрирует `Capabilities.FluidHandler.BLOCK` для FluidTankBlockEntity. Capability возвращает handler контроллера многоблочного бака; объём зависит от размера и настроек Create.
- Create Propulsion регистрирует жидкостный, векторный, жидкостный векторный, ионный, RCS, single-RCS и твердотопливный thrusters, а также `platinum_fluid_tank` и `platinum_fluid_vessel`.
- Блоки Propulsion используют собственный Sable force adapter. Create: Orbital не применяет дополнительную силу к тем же двигателям.
- Dev.7 читает резервуары через общий NeoForge FluidHandler, поэтому код не линкуется напрямую с optional-классами Create или Propulsion.

Исходники, сверенные для модели capability/registry:
- [Create FluidTankBlockEntity](https://github.com/Creators-of-Create/Create/blob/mc1.21.1/dev/src/main/java/com/simibubi/create/content/fluids/tank/FluidTankBlockEntity.java)
- [Create AllBlocks registration](https://github.com/Creators-of-Create/Create/blob/mc1.21.1/dev/src/main/java/com/simibubi/create/AllBlocks.java)
- [PropulsionBlocks registry](https://github.com/Propulsion-Team/create-propulsion-simulated/blob/main/src/main/java/dev/propulsionteam/propulsionsimulated/registries/PropulsionBlocks.java)
- [Propulsion PlatinumFluidTankBlockEntity](https://github.com/Propulsion-Team/create-propulsion-simulated/blob/main/src/main/java/dev/propulsionteam/propulsionsimulated/content/platinum/PlatinumFluidTankBlockEntity.java)

Эти ссылки подтверждают архитектуру и registry IDs из исходников, но не заменяют финальный runtime-тест на установленном pinned JAR и внутри Physical Assembler.


## Dev.169 — Dimensional Sable is now required

- The generated NeoForge metadata declares `dimensional_sable` as a required dependency at version 1.1.0 or newer.
- Gradle pins the exact NeoForge 1.1.0 Modrinth artifact and the compatibility task now requires five non-empty external artifacts.
- The connected-sublevel ship-transfer bridge remains reflection-based, but its dependency is no longer optional. The bridge targets the public `SubLevelWarper.getSubLevelGroup` and `warpConnectedSubLevels` methods.
- The startup status includes Dimensional Sable in the complete physics/space-transfer stack.
- A full live client and dedicated-server flight test is still required; compilation and unit tests alone cannot prove passenger restoration, connected-sublevel integrity, or momentum behavior in-game.


## Dev.170 — Deep Space resource validation

The `deep_space.json` dimension type used an invalid nested `value` object for its `minecraft:uniform` monster-spawn light provider. Minecraft 1.21.1 expects `min_inclusive` and `max_inclusive` beside `type`. The resource now matches the 1.21.1 vanilla Overworld codec shape. A JUnit regression test parses both Deep Space JSON files and checks the referenced dimension type and range values.
