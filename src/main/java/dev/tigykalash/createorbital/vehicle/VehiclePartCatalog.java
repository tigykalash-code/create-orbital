package dev.tigykalash.createorbital.vehicle;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * First-pass catalog for the starter rocket family.
 * Numeric values are balance-oriented game units, not real engineering data.
 */
public final class VehiclePartCatalog {
    public static final ComponentId COMMAND_MODULE = ComponentId.parse("create_orbital:command_module");
    public static final ComponentId FUSELAGE = ComponentId.parse("create_orbital:structural_fuselage");
    public static final ComponentId FUEL_TANK = ComponentId.parse("create_orbital:fuel_tank");
    public static final ComponentId ENGINE = ComponentId.parse("create_orbital:engine");
    public static final ComponentId DECOUPLER = ComponentId.parse("create_orbital:decoupler");
    public static final ComponentId PAYLOAD_BAY = ComponentId.parse("create_orbital:payload_bay");
    public static final ComponentId LANDING_GEAR = ComponentId.parse("create_orbital:landing_gear");

    private static final Map<ComponentId, VehiclePartDefinition> DEFINITIONS = Map.of(
            COMMAND_MODULE, new VehiclePartDefinition(COMMAND_MODULE, VehiclePartCategory.COMMAND_MODULE, 3.0d, 0),
            FUSELAGE, new VehiclePartDefinition(FUSELAGE, VehiclePartCategory.STRUCTURE, 2.0d, 0),
            FUEL_TANK, new VehiclePartDefinition(FUEL_TANK, VehiclePartCategory.FUEL_TANK, 5.0d, 640),
            ENGINE, new VehiclePartDefinition(ENGINE, VehiclePartCategory.ENGINE, 4.0d, 0),
            DECOUPLER, new VehiclePartDefinition(DECOUPLER, VehiclePartCategory.DECOUPLER, 1.2d, 0),
            PAYLOAD_BAY, new VehiclePartDefinition(PAYLOAD_BAY, VehiclePartCategory.PAYLOAD, 2.5d, 0),
            LANDING_GEAR, new VehiclePartDefinition(LANDING_GEAR, VehiclePartCategory.LANDING_GEAR, 0.8d, 0)
    );

    private VehiclePartCatalog() {
    }

    public static Map<ComponentId, VehiclePartDefinition> definitions() {
        return DEFINITIONS;
    }

    public static Optional<VehiclePartDefinition> find(final ComponentId id) {
        return Optional.ofNullable(DEFINITIONS.get(id));
    }

    public static List<VehiclePartDefinition> sortedDefinitions() {
        return DEFINITIONS.values().stream()
                .sorted(Comparator.comparing(definition -> definition.id().toString()))
                .toList();
    }
}
