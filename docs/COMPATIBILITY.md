# Create: Orbital — Stage 2 compatibility matrix

**Target:** Minecraft 1.21.1 · NeoForge 21.1.269 · Java 21

This file records the exact stable mod files selected for the first integration baseline. The CI task `verifyCompatibilityArtifacts` checks that Gradle can resolve these exact published files. It does **not** claim that the full group has already passed a Minecraft client/server launch test.

## Pinned baseline

| Mod | Selected release | Platform | Modrinth artifact |
|---|---:|---|---|
| Create | 6.0.10+mc1.21.1 | NeoForge | `maven.modrinth:LNytGWDc:UjX6dr61` |
| Sable | 2.0.7+mc1.21.1 | NeoForge | `maven.modrinth:T9PomCSv:vmXpTRHT` |
| Create Aeronautics | 1.3.3+mc1.21.1 | NeoForge | `maven.modrinth:oWaK0Q19:demX2roU` |
| Create Propulsion: Simulated | 2.1 | NeoForge | `maven.modrinth:ApkoHNO9:wejNGLcX` |

## Compatibility evidence

- All four selected releases are published for Minecraft 1.21.1 and NeoForge.
- Create Aeronautics' published metadata requires Create 6.0.10 or newer and Sable in the `[2.0.0, 3.0.0)` range. Sable 2.0.7 is inside that range.
- The Aeronautics source build for 1.3.3 uses NeoForge 21.1.247 as its baseline. The project targets 21.1.269, which is newer.
- The Sable 2.0.7 release build uses NeoForge 21.1.228 and Create 6.0.10. The project target is newer than the Sable baseline.
- Propulsion: Simulated describes itself as the NeoForge 1.21.1 addon for the Sable + Aeronautics ecosystem. Its 2.1 release notes mention lowering the minimum Sable and Aeronautics requirements.

These points make the selected versions a reasonable first test set. They do not replace an actual launch test; especially, the precise Propulsion 2.1 dependency range must be confirmed by loading the combined set.

## Integration boundaries

1. Sable remains the physics engine. Create: Orbital must not implement a competing block-physics simulation.
2. Aeronautics/Simulated remains responsible for assembling and managing physical contraptions. Our adapter layer will talk to its supported assembly and contraption APIs.
3. Propulsion: Simulated is the first candidate source for thruster behavior. We will wrap its supported propulsion integration rather than copy its implementation.
4. Create provides machinery, rotational power, logistics, and fluid transport. Its APIs are accessed through a separate compatibility adapter.
5. Third-party mods are **not** added to the published mod's required dependencies in this step. We first validate the development runtime, then make dependency policy explicit when the first feature actually needs it.

## Required Stage 2 tests

- Resolve all four exact artifacts from the Modrinth Maven repository.
- Launch a clean NeoForge 1.21.1 client with all four mods installed.
- Launch a dedicated server with the same mod set.
- Create and save a Sable/Aeronautics contraption; exit and reload the world.
- Verify that propulsion blocks load and that the combined stack reports no missing or conflicting dependencies.
- Record any API packages/classes used by the adapter before adding gameplay code.

## Source references

- Create 6.0.10 release: https://modrinth.com/mod/create/version/UjX6dr61
- Sable 2.0.7 release: https://modrinth.com/mod/sable/version/2.0.7%2Bmc1.21.1
- Sable 2.0.7 NeoForge source tag: https://github.com/ryanhcode/sable/releases/tag/mc1.21.1-2.0.7-neoforge
- Create Aeronautics 1.3.3 release: https://modrinth.com/mod/oWaK0Q19/version/1.3.3%2Bmc1.21.1
- Create Propulsion: Simulated 2.1 release: https://modrinth.com/mod/create-propulsion-simulated/version/wejNGLcX
- Create Aeronautics dependency/API project: https://github.com/Creators-of-Aeronautics/Simulated-Project
- Create Propulsion: Simulated source: https://github.com/Propulsion-Team/create-propulsion-simulated
