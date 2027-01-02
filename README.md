# Create: Orbital 2.0

Clean rewrite for Minecraft 1.21.1 / NeoForge 21.1.268 / Java 21.

## Current milestone: planetary horizon prototype

The first visual milestone replaces the old flat sky marker with a textured, curved planetary sphere. Its apparent angular radius is calculated from a separate game-scale visual radius and the camera altitude. The sphere fades in after the vanilla cloud deck and gets progressively smaller as altitude increases. Physical planet radii will remain separate for gravity and orbital calculations.

Current prototype limitations:
- Terra is the only body rendered.
- The first pass uses the camera's world Y and the vanilla cloud plane (Y=192) to make the effect easy to test.
- The next flight milestone will replace that temporary height source with authoritative Sable craft telemetry and planet-specific profiles (visual radius, cloud ceiling, atmosphere and surface frame).
- Terra currently uses a 120 km visual radius so the globe visibly shrinks by low orbit; this does not change physical gravity or orbital radii. The image is a procedural Minecraft-style test texture, not a final approved planet texture.

## Test in a development client

1. Build with Java 21 and Gradle 8.10.2 or newer.
2. Start the NeoForge client.
3. Enter a normal Overworld world and use creative flight.
4. Rise above Y=192. The planet sphere should fade in beneath the camera and become fully visible over the next few hundred blocks.
5. Continue ascending: the sphere should visibly shrink according to the visual-radius / altitude ratio.

This is a rendering prototype, not yet the complete rocket or orbital simulation.

## Planned architecture

- core: shared state, configuration and persistence
- vehicle: physical craft identity and block discovery
- assembly: readiness checks for Create / Aeronautics / Sable structures
- resources: fluids, fuel, oxidizer and FE
- propulsion: Orbital engines and optional Propulsion adapters
- cockpit: seat, avionics and MFD
- flight: flight controller and craft telemetry
- physics: narrow Sable integration layer
- orbital: orbital elements, maneuvers and transfers
- celestial: body catalog and surface frames
- atmosphere: atmosphere, heating and drag
- landing: heat shield, parachutes and touchdown
- client: planet, sky, cockpit and map rendering

The old VAB/3D rocket editor is intentionally not part of this rewrite.
