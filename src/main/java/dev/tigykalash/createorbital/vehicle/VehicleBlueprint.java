package dev.tigykalash.createorbital.vehicle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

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
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Blueprint name cannot be empty.");
        }
        if (name.length() > 64) {
            throw new IllegalArgumentException("Blueprint name cannot exceed 64 characters.");
        }

        parts = List.copyOf(parts);
    }

    /**
     * One placed component in local blueprint coordinates.
     */
    public record PartPlacement(
            ResourceLocation componentId,
            BlockPos localPosition,
            Direction facing,
            int stageIndex
    ) {
        public PartPlacement {
            Objects.requireNonNull(componentId, "componentId");
            Objects.requireNonNull(localPosition, "localPosition");
            Objects.requireNonNull(facing, "facing");

            localPosition = localPosition.immutable();
            if (stageIndex < 0) {
                throw new IllegalArgumentException("Stage index cannot be negative.");
            }
        }
    }
}
