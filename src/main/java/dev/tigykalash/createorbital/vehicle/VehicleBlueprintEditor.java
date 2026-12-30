package dev.tigykalash.createorbital.vehicle;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable blueprint editing operations used by both the command prototype
 * and the future Vehicle Assembly Building screen.
 */
public final class VehicleBlueprintEditor {
    public static final int MAX_PARTS = 4096;
    public static final int MIN_COORDINATE = -64;
    public static final int MAX_COORDINATE = 64;
    public static final int MAX_STAGE = 7;

    private VehicleBlueprintEditor() {
    }

    public static VehicleBlueprint add(
            final VehicleBlueprint blueprint,
            final VehicleBlueprint.PartPlacement placement
    ) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(placement, "placement");
        if (blueprint.parts().size() >= MAX_PARTS) {
            throw new IllegalArgumentException("A blueprint cannot contain more than " + MAX_PARTS + " components.");
        }
        validateCoordinate(placement.localPosition());
        if (containsPosition(blueprint.parts(), placement.localPosition())) {
            throw new IllegalArgumentException("That blueprint position is already occupied.");
        }
        final List<VehicleBlueprint.PartPlacement> parts = new ArrayList<>(blueprint.parts());
        parts.add(placement);
        return copyWithParts(blueprint, parts);
    }

    public static VehicleBlueprint remove(
            final VehicleBlueprint blueprint,
            final BlueprintPosition position
    ) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(position, "position");
        final List<VehicleBlueprint.PartPlacement> parts = new ArrayList<>(blueprint.parts());
        final boolean removed = parts.removeIf(part -> part.localPosition().equals(position));
        if (!removed) {
            throw new IllegalArgumentException("There is no component at " + position + ".");
        }
        return copyWithParts(blueprint, parts);
    }

    public static VehicleBlueprint move(
            final VehicleBlueprint blueprint,
            final BlueprintPosition from,
            final BlueprintPosition to
    ) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        validateCoordinate(to);

        final int index = indexAt(blueprint.parts(), from);
        if (index < 0) {
            throw new IllegalArgumentException("There is no component at " + from + ".");
        }
        if (!from.equals(to) && containsPosition(blueprint.parts(), to)) {
            throw new IllegalArgumentException("The destination position is already occupied.");
        }

        final List<VehicleBlueprint.PartPlacement> parts = new ArrayList<>(blueprint.parts());
        final VehicleBlueprint.PartPlacement old = parts.get(index);
        parts.set(index, new VehicleBlueprint.PartPlacement(
                old.componentId(), to, old.facing(), old.stageIndex(), old.rollDegrees()
        ));
        return copyWithParts(blueprint, parts);
    }

    public static VehicleBlueprint setFacing(
            final VehicleBlueprint blueprint,
            final BlueprintPosition position,
            final VehicleFacing facing
    ) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(facing, "facing");
        final int index = indexAt(blueprint.parts(), position);
        if (index < 0) {
            throw new IllegalArgumentException("There is no component at " + position + ".");
        }
        final List<VehicleBlueprint.PartPlacement> parts = new ArrayList<>(blueprint.parts());
        final VehicleBlueprint.PartPlacement old = parts.get(index);
        parts.set(index, new VehicleBlueprint.PartPlacement(
                old.componentId(), old.localPosition(), facing, old.stageIndex(), old.rollDegrees()
        ));
        return copyWithParts(blueprint, parts);
    }

    public static VehicleBlueprint setRoll(
            final VehicleBlueprint blueprint,
            final BlueprintPosition position,
            final int rollDegrees
    ) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(position, "position");
        final int normalizedRoll = Math.floorMod(rollDegrees, 360);
        if (normalizedRoll % 90 != 0) {
            throw new IllegalArgumentException("Roll must be a multiple of 90 degrees.");
        }
        final int index = indexAt(blueprint.parts(), position);
        if (index < 0) {
            throw new IllegalArgumentException("There is no component at " + position + ".");
        }
        final List<VehicleBlueprint.PartPlacement> parts = new ArrayList<>(blueprint.parts());
        final VehicleBlueprint.PartPlacement old = parts.get(index);
        parts.set(index, new VehicleBlueprint.PartPlacement(
                old.componentId(), old.localPosition(), old.facing(), old.stageIndex(), normalizedRoll
        ));
        return copyWithParts(blueprint, parts);
    }

    public static VehicleBlueprint setStage(
            final VehicleBlueprint blueprint,
            final BlueprintPosition position,
            final int stageIndex
    ) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(position, "position");
        if (stageIndex < 0 || stageIndex > MAX_STAGE) {
            throw new IllegalArgumentException("Stage index must be between 0 and " + MAX_STAGE + ".");
        }
        final int index = indexAt(blueprint.parts(), position);
        if (index < 0) {
            throw new IllegalArgumentException("There is no component at " + position + ".");
        }
        final List<VehicleBlueprint.PartPlacement> parts = new ArrayList<>(blueprint.parts());
        final VehicleBlueprint.PartPlacement old = parts.get(index);
        parts.set(index, new VehicleBlueprint.PartPlacement(
                old.componentId(), old.localPosition(), old.facing(), stageIndex, old.rollDegrees()
        ));
        return copyWithParts(blueprint, parts);
    }

    public static VehicleBlueprint clear(final VehicleBlueprint blueprint) {
        Objects.requireNonNull(blueprint, "blueprint");
        return copyWithParts(blueprint, List.of());
    }

    private static VehicleBlueprint copyWithParts(
            final VehicleBlueprint blueprint,
            final List<VehicleBlueprint.PartPlacement> parts
    ) {
        return new VehicleBlueprint(blueprint.id(), blueprint.name(), parts);
    }

    private static boolean containsPosition(
            final List<VehicleBlueprint.PartPlacement> parts,
            final BlueprintPosition position
    ) {
        return indexAt(parts, position) >= 0;
    }

    private static int indexAt(
            final List<VehicleBlueprint.PartPlacement> parts,
            final BlueprintPosition position
    ) {
        for (int index = 0; index < parts.size(); index++) {
            if (parts.get(index).localPosition().equals(position)) {
                return index;
            }
        }
        return -1;
    }

    private static void validateCoordinate(final BlueprintPosition position) {
        if (position.x() < MIN_COORDINATE || position.x() > MAX_COORDINATE
                || position.y() < MIN_COORDINATE || position.y() > MAX_COORDINATE
                || position.z() < MIN_COORDINATE || position.z() > MAX_COORDINATE) {
            throw new IllegalArgumentException("Component coordinates must be between -64 and 64.");
        }
    }
}
