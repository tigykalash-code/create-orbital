package dev.tigykalash.createorbital.vehicle;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable design-time representation of a vehicle before it is assembled
 * into a Sable/Aeronautics physical structure.
 */
public record VehicleBlueprint(UUID id, String name, List<PartPlacement> parts) {
    public VehicleBlueprint {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(parts, "parts");
        name = name.trim();
        if (name.isEmpty()) throw new IllegalArgumentException("Blueprint name cannot be empty.");
        if (name.length() > 64) throw new IllegalArgumentException("Blueprint name cannot exceed 64 characters.");
        parts = List.copyOf(parts);
    }

    /** One placed component in local blueprint coordinates, including editor settings. */
    public record PartPlacement(
            ComponentId componentId,
            BlueprintPosition localPosition,
            VehicleFacing facing,
            int stageIndex,
            int rollDegrees,
            int thrustLimitPercent,
            int fuelFillPercent,
            int separationDelayTicks
    ) {
        public PartPlacement(ComponentId componentId, BlueprintPosition localPosition,
                VehicleFacing facing, int stageIndex) {
            this(componentId, localPosition, facing, stageIndex, 0, 100, 100, 0);
        }

        public PartPlacement(ComponentId componentId, BlueprintPosition localPosition,
                VehicleFacing facing, int stageIndex, int rollDegrees) {
            this(componentId, localPosition, facing, stageIndex, rollDegrees, 100, 100, 0);
        }

        public PartPlacement {
            Objects.requireNonNull(componentId, "componentId");
            Objects.requireNonNull(localPosition, "localPosition");
            Objects.requireNonNull(facing, "facing");
            if (stageIndex < 0) throw new IllegalArgumentException("Stage index cannot be negative.");
            rollDegrees = Math.floorMod(rollDegrees, 360);
            if (rollDegrees % 90 != 0) throw new IllegalArgumentException("Roll must be a multiple of 90 degrees.");
            if (thrustLimitPercent < 0 || thrustLimitPercent > 100) {
                throw new IllegalArgumentException("Thrust limit must be between 0 and 100 percent.");
            }
            if (fuelFillPercent < 0 || fuelFillPercent > 100) {
                throw new IllegalArgumentException("Fuel fill must be between 0 and 100 percent.");
            }
            if (separationDelayTicks < 0 || separationDelayTicks > 200) {
                throw new IllegalArgumentException("Separation delay must be between 0 and 200 ticks.");
            }
        }

        /** Changes placement/orientation while preserving per-component settings. */
        public PartPlacement withGeometry(BlueprintPosition position, VehicleFacing newFacing,
                int newStage, int newRollDegrees) {
            return new PartPlacement(componentId, position, newFacing, newStage, newRollDegrees,
                    thrustLimitPercent, fuelFillPercent, separationDelayTicks);
        }

        /** Changes settings while preserving placement/orientation. */
        public PartPlacement withSettings(int newThrustLimitPercent, int newFuelFillPercent,
                int newSeparationDelayTicks) {
            return new PartPlacement(componentId, localPosition, facing, stageIndex, rollDegrees,
                    newThrustLimitPercent, newFuelFillPercent, newSeparationDelayTicks);
        }
    }
}
