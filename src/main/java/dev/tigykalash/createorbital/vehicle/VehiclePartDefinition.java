package dev.tigykalash.createorbital.vehicle;

import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/**
 * Static gameplay properties of a buildable vehicle component.
 *
 * Mass and fuel capacity use mod-defined game units; they are not real-world
 * engineering specifications.
 */
public record VehiclePartDefinition(
        ResourceLocation id,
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
        if (category == VehiclePartCategory.FUEL_TANK && fuelCapacityUnits == 0) {
            throw new IllegalArgumentException("A fuel tank must have a positive capacity.");
        }
        if (category != VehiclePartCategory.FUEL_TANK && fuelCapacityUnits != 0) {
            throw new IllegalArgumentException("Only fuel-tank components can define fuel capacity.");
        }
    }
}
