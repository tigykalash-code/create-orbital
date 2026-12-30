# Vehicle Assembly Building — конструктор ракет

Prototype: 0.1.0-dev.8.

## What works in the current builder

Blueprints are server-authoritative and saved in world SavedData. Each design has an owner, UUID, name, ordered stage assignments and local coordinates.

Editing operations:
- Create a new blueprint or generate the starter rocket template.
- Add parts from the native/external component catalog.
- List all placements and inspect each placement.
- Move components to another local coordinate.
- Change the facing of an individual component.
- Assign components to stages 0–7.
- Remove a component by local coordinate.
- Clear the complete blueprint.
- Validate required command module, engine, overlapping coordinates and consecutive stage numbering.
- Read a tank's real amount/capacity via the generic NeoForge FluidHandler capability.

All edits validate coordinates and occupancy and are saved immediately. Blueprint changes do not mutate the source object, and multiplayer ownership is checked server-side.

## In-game commands

- `/orbital blueprint template starter <name>` — create an eight-part starter rocket plan.
- `/orbital blueprint create <name>` — create an empty design.
- `/orbital parts` — show native and external parts.
- `/orbital blueprint add <uuid> <component> <x> <y> <z> <facing> <stage>` — place a part.
- `/orbital blueprint show <uuid>` — inspect all placed components.
- `/orbital blueprint move <uuid> <x> <y> <z> <toX> <toY> <toZ>` — move a placed part.
- `/orbital blueprint facing <uuid> <x> <y> <z> <direction>` — rotate its facing.
- `/orbital blueprint stage <uuid> <x> <y> <z> <0..7>` — change its stage.
- `/orbital blueprint remove <uuid> <x> <y> <z>` — remove a part.
- `/orbital blueprint clear <uuid>` — clear the design.
- `/orbital blueprint validate <uuid>` — run the preflight checks.
- `/orbital blueprint info <uuid>` — summary and calculations.
- `/orbital blueprint list` — list owned blueprints.
- `/orbital blueprint delete <uuid>` — delete a design.
- `/orbital tank <x> <y> <z>` — inspect a selected fluid capability.

Directions: `north`, `south`, `east`, `west`, `up`, `down`.
The blueprint coordinate volume is -64..64 per axis. The stage range is 0..7. The maximum is 4096 placements per blueprint.

## Blockbench assets

Editable `.bbmodel` files are in `designs/blockbench`:

- `components/command_capsule.bbmodel`
- `components/stage_separator.bbmodel`
- `components/payload_fairing.bbmodel`
- `rockets/starter_launcher.bbmodel`
- `rockets/heavy_launcher.bbmodel`
- `rockets/probe_launcher.bbmodel`

The models contain editable cuboid geometry and group labels. No generated images or raster textures were created for this iteration. For the three rocket layout models, Create tank and Propulsion thruster shapes are explicitly marked as external layout proxies: their geometry is for arrangement review only and must not be registered as replacement blocks. Only Orbital-owned components are candidates for custom models.

## Not claimed complete yet

This is a usable server-side blueprint builder, not a finished graphical VAB. It does not yet render a live 3D ghost or automatically turn a blueprint into an Aeronautics/Sable physical assembly. Those steps require a dedicated screen/preview renderer and a runtime-tested assembly adapter against the exact installed Aeronautics 1.3.3 / Sable 2.0.7 / Simulated 2.1 stack.
