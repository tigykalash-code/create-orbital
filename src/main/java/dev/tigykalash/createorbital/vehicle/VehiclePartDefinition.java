package dev.tigykalash.createorbital.vehicle;

import java.util.Objects;

/**
 * Static gameplay properties of a buildable vehicle component.
 *
 * Mass and fixed fuel capacity use mod-defined game units, not real-world
 * engineering specifications. An external FUEL_TANK may use capacity 0 to
 * indicate that its capacity is read dynamically from a fluid capability.
 */
public record VehiclePartDefinition(
        ComponentId id,
        VehiclePartCategory category,
        double dryMassUnits,
        int fuelCapacityUnits
) {
    public VehiclePartDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(category, "category");

        if (!Double.isFinite(dryMassUnits) || dryMassUnits < 0.0d) {
            throw new IllegalArgumentException("Dry mass must be a finite, non-negative game value.");
        }
        if (fuelCapacityUnits < 0) {
            throw new IllegalArgumentException("Fuel capacity cannot be negative.");
        }
        if (category != VehiclePartCategory.FUEL_TANK && fuelCapacityUnits != 0) {
            throw new IllegalArgumentException("Only fuel-tank components can define fuel capacity.");
        }
    }

    public boolean hasDynamicFuelCapacity() {
        return category == VehiclePartCategory.FUEL_TANK && fuelCapacityUnits == 0;
    }
}
