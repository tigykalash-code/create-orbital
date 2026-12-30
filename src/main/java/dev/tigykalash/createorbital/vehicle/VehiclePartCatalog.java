package dev.tigykalash.createorbital.vehicle;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Catalog of native Orbital parts and verified external component identifiers.
 *
 * External IDs are catalog entries only; no external source classes are
 * linked at compile time. Optional integrations remain optional.
 */
public final class VehiclePartCatalog {
    // Native Orbital components.
    public static final ComponentId COMMAND_MODULE = ComponentId.parse("create_orbital:command_module");
    public static final ComponentId FUSELAGE = ComponentId.parse("create_orbital:structural_fuselage");
    public static final ComponentId FUEL_TANK = ComponentId.parse("create_orbital:fuel_tank");
    public static final ComponentId ENGINE = ComponentId.parse("create_orbital:engine");
    public static final ComponentId DECOUPLER = ComponentId.parse("create_orbital:decoupler");
    public static final ComponentId PAYLOAD_BAY = ComponentId.parse("create_orbital:payload_bay");
    public static final ComponentId LANDING_GEAR = ComponentId.parse("create_orbital:landing_gear");

    // Native Orbital propulsion line. Values are gameplay balance units.
    public static final ComponentId ENGINE_LIQUID_SMALL = ComponentId.parse("create_orbital:engine_liquid_small");
    public static final ComponentId ENGINE_LIQUID_HEAVY = ComponentId.parse("create_orbital:engine_liquid_heavy");
    public static final ComponentId ENGINE_VACUUM = ComponentId.parse("create_orbital:engine_vacuum");
    public static final ComponentId ENGINE_SOLID_BOOSTER = ComponentId.parse("create_orbital:engine_solid_booster");
    public static final ComponentId ENGINE_ION = ComponentId.parse("create_orbital:engine_ion");
    public static final ComponentId ENGINE_RCS = ComponentId.parse("create_orbital:engine_rcs");

    // Create fluid storage.
    public static final ComponentId CREATE_FLUID_TANK = ComponentId.parse("create:fluid_tank");

    // Create Propulsion: Simulated fluid storage and engines.
    public static final ComponentId PROPULSION_FLUID_TANK =
            ComponentId.parse("createpropulsion:platinum_fluid_tank");
    public static final ComponentId PROPULSION_FLUID_VESSEL =
            ComponentId.parse("createpropulsion:platinum_fluid_vessel");
    public static final ComponentId PROPULSION_THRUSTER =
            ComponentId.parse("createpropulsion:thruster");
    public static final ComponentId PROPULSION_VECTOR_THRUSTER =
            ComponentId.parse("createpropulsion:vector_thruster");
    public static final ComponentId PROPULSION_LIQUID_VECTOR_THRUSTER =
            ComponentId.parse("createpropulsion:liquid_vector_thruster");
    public static final ComponentId PROPULSION_ION_THRUSTER =
            ComponentId.parse("createpropulsion:ion_thruster");
    public static final ComponentId PROPULSION_SOLID_FUEL_THRUSTER =
            ComponentId.parse("createpropulsion:solid_fuel_thruster");
    public static final ComponentId PROPULSION_RCS_THRUSTER =
            ComponentId.parse("createpropulsion:rcs_thruster");
    public static final ComponentId PROPULSION_SINGLE_RCS_THRUSTER =
            ComponentId.parse("createpropulsion:single_rcs_thruster");

    private static final Map<ComponentId, VehiclePartDefinition> DEFINITIONS = Map.ofEntries(
            Map.entry(COMMAND_MODULE, new VehiclePartDefinition(COMMAND_MODULE, VehiclePartCategory.COMMAND_MODULE, 3.0d, 0)),
            Map.entry(FUSELAGE, new VehiclePartDefinition(FUSELAGE, VehiclePartCategory.STRUCTURE, 2.0d, 0)),
            Map.entry(FUEL_TANK, new VehiclePartDefinition(FUEL_TANK, VehiclePartCategory.FUEL_TANK, 5.0d, 640)),
            Map.entry(ENGINE, new VehiclePartDefinition(ENGINE, VehiclePartCategory.ENGINE, 4.0d, 0)),
            Map.entry(ENGINE_LIQUID_SMALL, new VehiclePartDefinition(ENGINE_LIQUID_SMALL, VehiclePartCategory.ENGINE, 2.8d, 0)),
            Map.entry(ENGINE_LIQUID_HEAVY, new VehiclePartDefinition(ENGINE_LIQUID_HEAVY, VehiclePartCategory.ENGINE, 8.5d, 0)),
            Map.entry(ENGINE_VACUUM, new VehiclePartDefinition(ENGINE_VACUUM, VehiclePartCategory.ENGINE, 3.6d, 0)),
            Map.entry(ENGINE_SOLID_BOOSTER, new VehiclePartDefinition(ENGINE_SOLID_BOOSTER, VehiclePartCategory.ENGINE, 6.0d, 0)),
            Map.entry(ENGINE_ION, new VehiclePartDefinition(ENGINE_ION, VehiclePartCategory.ENGINE, 1.8d, 0)),
            Map.entry(ENGINE_RCS, new VehiclePartDefinition(ENGINE_RCS, VehiclePartCategory.ATTITUDE_CONTROL, 0.45d, 0)),
            Map.entry(DECOUPLER, new VehiclePartDefinition(DECOUPLER, VehiclePartCategory.DECOUPLER, 1.2d, 0)),
            Map.entry(PAYLOAD_BAY, new VehiclePartDefinition(PAYLOAD_BAY, VehiclePartCategory.PAYLOAD, 2.5d, 0)),
            Map.entry(LANDING_GEAR, new VehiclePartDefinition(LANDING_GEAR, VehiclePartCategory.LANDING_GEAR, 0.8d, 0)),

            // External tank capacities are queried from FluidHandler in the live world.
            Map.entry(CREATE_FLUID_TANK, new VehiclePartDefinition(CREATE_FLUID_TANK, VehiclePartCategory.FUEL_TANK, 5.0d, 0)),
            Map.entry(PROPULSION_FLUID_TANK, new VehiclePartDefinition(PROPULSION_FLUID_TANK, VehiclePartCategory.FUEL_TANK, 5.5d, 0)),
            Map.entry(PROPULSION_FLUID_VESSEL, new VehiclePartDefinition(PROPULSION_FLUID_VESSEL, VehiclePartCategory.FUEL_TANK, 3.0d, 0)),

            // Existing Propulsion: Simulated engines; Orbital does not duplicate their thrust physics.
            Map.entry(PROPULSION_THRUSTER, new VehiclePartDefinition(PROPULSION_THRUSTER, VehiclePartCategory.ENGINE, 4.0d, 0)),
            Map.entry(PROPULSION_VECTOR_THRUSTER, new VehiclePartDefinition(PROPULSION_VECTOR_THRUSTER, VehiclePartCategory.ENGINE, 4.5d, 0)),
            Map.entry(PROPULSION_LIQUID_VECTOR_THRUSTER, new VehiclePartDefinition(PROPULSION_LIQUID_VECTOR_THRUSTER, VehiclePartCategory.ENGINE, 4.5d, 0)),
            Map.entry(PROPULSION_ION_THRUSTER, new VehiclePartDefinition(PROPULSION_ION_THRUSTER, VehiclePartCategory.ENGINE, 3.5d, 0)),
            Map.entry(PROPULSION_SOLID_FUEL_THRUSTER, new VehiclePartDefinition(PROPULSION_SOLID_FUEL_THRUSTER, VehiclePartCategory.ENGINE, 4.0d, 0)),
            Map.entry(PROPULSION_RCS_THRUSTER, new VehiclePartDefinition(PROPULSION_RCS_THRUSTER, VehiclePartCategory.ATTITUDE_CONTROL, 1.0d, 0)),
            Map.entry(PROPULSION_SINGLE_RCS_THRUSTER, new VehiclePartDefinition(PROPULSION_SINGLE_RCS_THRUSTER, VehiclePartCategory.ATTITUDE_CONTROL, 0.6d, 0))
    );

    private static final Map<ComponentId, VehicleEngineProfile> ENGINE_PROFILES = Map.of(
            ENGINE_LIQUID_SMALL, new VehicleEngineProfile(ENGINE_LIQUID_SMALL,
                    VehicleEngineProfile.Role.MAIN_ENGINE, VehicleEngineProfile.Propellant.LIQUID, 120, 3, 1.0d, true),
            ENGINE_LIQUID_HEAVY, new VehicleEngineProfile(ENGINE_LIQUID_HEAVY,
                    VehicleEngineProfile.Role.MAIN_ENGINE, VehicleEngineProfile.Propellant.LIQUID, 520, 12, 0.95d, true),
            ENGINE_VACUUM, new VehicleEngineProfile(ENGINE_VACUUM,
                    VehicleEngineProfile.Role.MAIN_ENGINE, VehicleEngineProfile.Propellant.LIQUID, 180, 2, 1.65d, false),
            ENGINE_SOLID_BOOSTER, new VehicleEngineProfile(ENGINE_SOLID_BOOSTER,
                    VehicleEngineProfile.Role.MAIN_ENGINE, VehicleEngineProfile.Propellant.SOLID, 430, 0, 0.9d, false),
            ENGINE_ION, new VehicleEngineProfile(ENGINE_ION,
                    VehicleEngineProfile.Role.MAIN_ENGINE, VehicleEngineProfile.Propellant.ELECTRIC, 24, 1, 1.0d, false),
            ENGINE_RCS, new VehicleEngineProfile(ENGINE_RCS,
                    VehicleEngineProfile.Role.ATTITUDE_CONTROL, VehicleEngineProfile.Propellant.MONOPROPELLANT, 8, 1, 1.0d, false)
    );

    private static final Map<String, ComponentId> COMMAND_ALIASES = Map.ofEntries(
            Map.entry("command_module", COMMAND_MODULE),
            Map.entry("structural_fuselage", FUSELAGE),
            Map.entry("fuel_tank", FUEL_TANK),
            Map.entry("engine", ENGINE),
            Map.entry("engine_liquid_small", ENGINE_LIQUID_SMALL),
            Map.entry("engine_liquid_heavy", ENGINE_LIQUID_HEAVY),
            Map.entry("engine_vacuum", ENGINE_VACUUM),
            Map.entry("engine_solid_booster", ENGINE_SOLID_BOOSTER),
            Map.entry("engine_ion", ENGINE_ION),
            Map.entry("engine_rcs", ENGINE_RCS),
            Map.entry("decoupler", DECOUPLER),
            Map.entry("payload_bay", PAYLOAD_BAY),
            Map.entry("landing_gear", LANDING_GEAR),
            Map.entry("create_fluid_tank", CREATE_FLUID_TANK),
            Map.entry("propulsion_fluid_tank", PROPULSION_FLUID_TANK),
            Map.entry("propulsion_fluid_vessel", PROPULSION_FLUID_VESSEL),
            Map.entry("propulsion_thruster", PROPULSION_THRUSTER),
            Map.entry("propulsion_vector_thruster", PROPULSION_VECTOR_THRUSTER),
            Map.entry("propulsion_liquid_vector_thruster", PROPULSION_LIQUID_VECTOR_THRUSTER),
            Map.entry("propulsion_ion_thruster", PROPULSION_ION_THRUSTER),
            Map.entry("propulsion_solid_fuel_thruster", PROPULSION_SOLID_FUEL_THRUSTER),
            Map.entry("propulsion_rcs_thruster", PROPULSION_RCS_THRUSTER),
            Map.entry("propulsion_single_rcs_thruster", PROPULSION_SINGLE_RCS_THRUSTER)
    );

    private VehiclePartCatalog() {
    }

    public static Map<ComponentId, VehiclePartDefinition> definitions() {
        return DEFINITIONS;
    }

    public static Map<ComponentId, VehicleEngineProfile> engineProfiles() {
        return ENGINE_PROFILES;
    }

    public static Optional<VehicleEngineProfile> engineProfile(final ComponentId id) {
        return Optional.ofNullable(ENGINE_PROFILES.get(id));
    }

    public static Optional<VehiclePartDefinition> find(final ComponentId id) {
        return Optional.ofNullable(DEFINITIONS.get(id));
    }

    public static Optional<VehiclePartDefinition> findByAlias(final String alias) {
        if (alias == null) {
            return Optional.empty();
        }
        final ComponentId id = COMMAND_ALIASES.get(alias.toLowerCase(java.util.Locale.ROOT));
        return id == null ? Optional.empty() : find(id);
    }

    public static List<VehiclePartDefinition> sortedDefinitions() {
        return DEFINITIONS.values().stream()
                .sorted(Comparator.comparing(definition -> definition.id().toString()))
                .toList();
    }
}
