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

    /** Replaces the complete component list after validating it as one blueprint snapshot. */
    public static VehicleBlueprint replaceAll(final VehicleBlueprint blueprint,
            final List<VehicleBlueprint.PartPlacement> placements) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(placements, "placements");
        if (placements.size() > MAX_PARTS) {
            throw new IllegalArgumentException("A blueprint cannot contain more than " + MAX_PARTS + " components.");
        }
        final java.util.Set<BlueprintPosition> positions = new java.util.HashSet<>();
        for (VehicleBlueprint.PartPlacement placement : placements) {
            Objects.requireNonNull(placement, "placement");
            validateCoordinate(placement.localPosition());
            if (placement.stageIndex() > MAX_STAGE) {
                throw new IllegalArgumentException("Stage index must be between 0 and " + MAX_STAGE + ".");
            }
            validatePlacementSettings(placement);
            if (!positions.add(placement.localPosition())) {
                throw new IllegalArgumentException("Blueprint snapshot contains duplicate component positions.");
            }
        }
        return copyWithParts(blueprint, placements);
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
        validatePlacementSettings(placement);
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

    /** Removes a selected group atomically after validating every source position. */
    public static VehicleBlueprint removeGroup(final VehicleBlueprint blueprint,
            final List<BlueprintPosition> positions) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(positions, "positions");
        if (positions.isEmpty()) throw new IllegalArgumentException("Select at least one component.");
        final java.util.Set<BlueprintPosition> selected = new java.util.HashSet<>(positions);
        if (selected.size() != positions.size()) {
            throw new IllegalArgumentException("Selected positions contain duplicates.");
        }
        for (BlueprintPosition position : selected) {
            if (indexAt(blueprint.parts(), position) < 0) {
                throw new IllegalArgumentException("There is no component at " + position + ".");
            }
        }
        final List<VehicleBlueprint.PartPlacement> remaining = new ArrayList<>(blueprint.parts().size() - selected.size());
        for (VehicleBlueprint.PartPlacement part : blueprint.parts()) {
            if (!selected.contains(part.localPosition())) remaining.add(part);
        }
        return copyWithParts(blueprint, remaining);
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
        parts.set(index, old.withGeometry(to, old.facing(), old.stageIndex(), old.rollDegrees()));
        return copyWithParts(blueprint, parts);
    }

    /** Mirrors a selected group across a vertical plane through the selected pivot. */
    public static VehicleBlueprint mirrorGroup(final VehicleBlueprint blueprint,
            final List<BlueprintPosition> sources, final BlueprintPosition pivot, final String axis) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(sources, "sources");
        Objects.requireNonNull(pivot, "pivot");
        Objects.requireNonNull(axis, "axis");
        validateCoordinate(pivot);
        final boolean mirrorX = axis.equalsIgnoreCase("x");
        final boolean mirrorZ = axis.equalsIgnoreCase("z");
        if (!mirrorX && !mirrorZ) {
            throw new IllegalArgumentException("Mirror axis must be x or z.");
        }
        if (sources.isEmpty()) throw new IllegalArgumentException("Select at least one component.");
        final java.util.Set<BlueprintPosition> selected = new java.util.HashSet<>(sources);
        if (selected.size() != sources.size()) {
            throw new IllegalArgumentException("Selected positions contain duplicates.");
        }
        if (!selected.contains(pivot)) {
            throw new IllegalArgumentException("The mirror pivot must be part of the selected group.");
        }
        for (BlueprintPosition source : selected) {
            if (indexAt(blueprint.parts(), source) < 0) {
                throw new IllegalArgumentException("A selected component no longer exists at " + source + ".");
            }
        }

        final java.util.Map<BlueprintPosition, VehicleBlueprint.PartPlacement> mirrored = new java.util.HashMap<>();
        final java.util.Set<BlueprintPosition> destinations = new java.util.HashSet<>();
        for (VehicleBlueprint.PartPlacement part : blueprint.parts()) {
            if (!selected.contains(part.localPosition())) continue;
            final BlueprintPosition source = part.localPosition();
            final BlueprintPosition target = mirrorX
                    ? new BlueprintPosition(2 * pivot.x() - source.x(), source.y(), source.z())
                    : new BlueprintPosition(source.x(), source.y(), 2 * pivot.z() - source.z());
            validateCoordinate(target);
            if (!destinations.add(target)) {
                throw new IllegalArgumentException("Group mirroring creates duplicate destination cells.");
            }
            if (containsPosition(blueprint.parts(), target) && !selected.contains(target)) {
                throw new IllegalArgumentException("Group mirroring would collide with an unselected component at " + target + ".");
            }
            VehicleFacing facing = part.facing();
            if (mirrorX) {
                if (facing == VehicleFacing.EAST) facing = VehicleFacing.WEST;
                else if (facing == VehicleFacing.WEST) facing = VehicleFacing.EAST;
            } else {
                if (facing == VehicleFacing.NORTH) facing = VehicleFacing.SOUTH;
                else if (facing == VehicleFacing.SOUTH) facing = VehicleFacing.NORTH;
            }
            mirrored.put(source, part.withGeometry(target, facing, part.stageIndex(),
                    Math.floorMod(-part.rollDegrees(), 360)));
        }

        final List<VehicleBlueprint.PartPlacement> updated = new ArrayList<>(blueprint.parts().size());
        for (VehicleBlueprint.PartPlacement part : blueprint.parts()) {
            updated.add(selected.contains(part.localPosition()) ? mirrored.get(part.localPosition()) : part);
        }
        return copyWithParts(blueprint, updated);
    }

    /** Duplicates a group with one checked offset, preserving each part's stage and orientation. */
    public static VehicleBlueprint duplicateGroup(final VehicleBlueprint blueprint,
            final List<BlueprintPosition> sources, final int dx, final int dy, final int dz) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(sources, "sources");
        if (sources.isEmpty()) throw new IllegalArgumentException("Select at least one component.");
        if (dx == 0 && dy == 0 && dz == 0) {
            throw new IllegalArgumentException("Choose a non-zero offset for the duplicate.");
        }
        final java.util.Set<BlueprintPosition> selected = new java.util.HashSet<>(sources);
        if (selected.size() != sources.size()) {
            throw new IllegalArgumentException("Selected positions contain duplicates.");
        }
        for (BlueprintPosition source : selected) {
            if (indexAt(blueprint.parts(), source) < 0) {
                throw new IllegalArgumentException("A selected component no longer exists at " + source + ".");
            }
        }
        if (blueprint.parts().size() + selected.size() > MAX_PARTS) {
            throw new IllegalArgumentException("The blueprint cannot contain more than " + MAX_PARTS + " components.");
        }
        final java.util.Set<BlueprintPosition> destinations = new java.util.HashSet<>();
        final List<VehicleBlueprint.PartPlacement> copies = new ArrayList<>(selected.size());
        for (VehicleBlueprint.PartPlacement part : blueprint.parts()) {
            if (!selected.contains(part.localPosition())) continue;
            final BlueprintPosition source = part.localPosition();
            final BlueprintPosition target = new BlueprintPosition(
                    source.x() + dx, source.y() + dy, source.z() + dz);
            validateCoordinate(target);
            if (!destinations.add(target) || containsPosition(blueprint.parts(), target)) {
                throw new IllegalArgumentException("Group duplication would occupy an existing component at " + target + ".");
            }
            copies.add(part.withGeometry(target, part.facing(), part.stageIndex(), part.rollDegrees()));
        }
        final List<VehicleBlueprint.PartPlacement> updated = new ArrayList<>(blueprint.parts().size() + copies.size());
        updated.addAll(blueprint.parts());
        updated.addAll(copies);
        return copyWithParts(blueprint, updated);
    }

    /** Atomically translates a group, allowing destination cells occupied by the group itself. */
    public static VehicleBlueprint translateGroup(final VehicleBlueprint blueprint,
            final List<BlueprintPosition> sources, final int dx, final int dy, final int dz) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(sources, "sources");
        if (sources.isEmpty()) throw new IllegalArgumentException("Select at least one component.");
        final java.util.Set<BlueprintPosition> selected = new java.util.HashSet<>(sources);
        if (selected.size() != sources.size()) throw new IllegalArgumentException("Selected positions contain duplicates.");
        for (BlueprintPosition source : selected) {
            if (indexAt(blueprint.parts(), source) < 0) throw new IllegalArgumentException("A selected component no longer exists at " + source + ".");
        }
        final java.util.Set<BlueprintPosition> destinations = new java.util.HashSet<>();
        for (BlueprintPosition source : selected) {
            final BlueprintPosition target = new BlueprintPosition(source.x() + dx, source.y() + dy, source.z() + dz);
            validateCoordinate(target);
            if (!destinations.add(target)) throw new IllegalArgumentException("Group movement creates duplicate destination cells.");
            if (containsPosition(blueprint.parts(), target) && !selected.contains(target))
                throw new IllegalArgumentException("Group movement would collide with an unselected component at " + target + ".");
        }
        final List<VehicleBlueprint.PartPlacement> moved = new ArrayList<>(blueprint.parts().size());
        for (VehicleBlueprint.PartPlacement part : blueprint.parts()) {
            if (selected.contains(part.localPosition())) {
                final BlueprintPosition p = part.localPosition();
                moved.add(part.withGeometry(
                        new BlueprintPosition(p.x() + dx, p.y() + dy, p.z() + dz),
                        part.facing(), part.stageIndex(), part.rollDegrees()));
            } else moved.add(part);
        }
        return copyWithParts(blueprint, moved);
    }
    /**
     * Rotates a selected group around the vertical Y axis in clockwise
     * quarter-turns, using a selected component as the fixed pivot.
     */
    public static VehicleBlueprint rotateGroupAroundY(final VehicleBlueprint blueprint,
            final List<BlueprintPosition> sources, final BlueprintPosition pivot, final int quarterTurns) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(sources, "sources");
        Objects.requireNonNull(pivot, "pivot");
        validateCoordinate(pivot);
        if (sources.isEmpty()) throw new IllegalArgumentException("Select at least one component.");
        final java.util.Set<BlueprintPosition> selected = new java.util.HashSet<>(sources);
        if (selected.size() != sources.size()) {
            throw new IllegalArgumentException("Selected positions contain duplicates.");
        }
        if (!selected.contains(pivot)) {
            throw new IllegalArgumentException("The rotation pivot must be part of the selected group.");
        }
        for (BlueprintPosition source : selected) {
            if (indexAt(blueprint.parts(), source) < 0) {
                throw new IllegalArgumentException("A selected component no longer exists at " + source + ".");
            }
        }

        final int turns = Math.floorMod(quarterTurns, 4);
        if (turns == 0) return blueprint;
        final java.util.Map<BlueprintPosition, VehicleBlueprint.PartPlacement> rotated = new java.util.HashMap<>();
        final java.util.Set<BlueprintPosition> destinations = new java.util.HashSet<>();
        for (VehicleBlueprint.PartPlacement part : blueprint.parts()) {
            if (!selected.contains(part.localPosition())) continue;
            final BlueprintPosition source = part.localPosition();
            int relativeX = source.x() - pivot.x();
            int relativeZ = source.z() - pivot.z();
            VehicleFacing facing = part.facing();
            int roll = part.rollDegrees();
            for (int turn = 0; turn < turns; turn++) {
                final int nextX = -relativeZ;
                relativeZ = relativeX;
                relativeX = nextX;
                facing = rotateFacingClockwise(facing);
                if (facing == VehicleFacing.UP) roll = Math.floorMod(roll - 90, 360);
                else if (facing == VehicleFacing.DOWN) roll = Math.floorMod(roll + 90, 360);
            }
            final BlueprintPosition target = new BlueprintPosition(
                    pivot.x() + relativeX, source.y(), pivot.z() + relativeZ);
            validateCoordinate(target);
            if (!destinations.add(target)) {
                throw new IllegalArgumentException("Group rotation creates duplicate destination cells.");
            }
            if (containsPosition(blueprint.parts(), target) && !selected.contains(target)) {
                throw new IllegalArgumentException("Group rotation would collide with an unselected component at " + target + ".");
            }
            rotated.put(source, part.withGeometry(target, facing, part.stageIndex(), roll));
        }

        final List<VehicleBlueprint.PartPlacement> updated = new ArrayList<>(blueprint.parts().size());
        for (VehicleBlueprint.PartPlacement part : blueprint.parts()) {
            updated.add(selected.contains(part.localPosition()) ? rotated.get(part.localPosition()) : part);
        }
        return copyWithParts(blueprint, updated);
    }

    private static VehicleFacing rotateFacingClockwise(final VehicleFacing facing) {
        return switch (facing) {
            case NORTH -> VehicleFacing.EAST;
            case EAST -> VehicleFacing.SOUTH;
            case SOUTH -> VehicleFacing.WEST;
            case WEST -> VehicleFacing.NORTH;
            case UP -> VehicleFacing.UP;
            case DOWN -> VehicleFacing.DOWN;
        };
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
        parts.set(index, old.withGeometry(old.localPosition(), facing, old.stageIndex(), old.rollDegrees()));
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
        parts.set(index, old.withGeometry(old.localPosition(), old.facing(), old.stageIndex(), normalizedRoll));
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
        parts.set(index, old.withGeometry(old.localPosition(), old.facing(), stageIndex, old.rollDegrees()));
        return copyWithParts(blueprint, parts);
    }

    /** Atomically assigns one stage to every selected component. */
    public static VehicleBlueprint setStageGroup(final VehicleBlueprint blueprint,
            final List<BlueprintPosition> positions, final int stageIndex) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(positions, "positions");
        if (stageIndex < 0 || stageIndex > MAX_STAGE) {
            throw new IllegalArgumentException("Stage index must be between 0 and " + MAX_STAGE + ".");
        }
        if (positions.isEmpty()) throw new IllegalArgumentException("Select at least one component.");
        final java.util.Set<BlueprintPosition> selected = new java.util.HashSet<>(positions);
        if (selected.size() != positions.size()) throw new IllegalArgumentException("Selected positions contain duplicates.");
        for (BlueprintPosition position : selected) {
            if (indexAt(blueprint.parts(), position) < 0) {
                throw new IllegalArgumentException("There is no component at " + position + ".");
            }
        }
        final List<VehicleBlueprint.PartPlacement> updated = new ArrayList<>(blueprint.parts().size());
        for (VehicleBlueprint.PartPlacement part : blueprint.parts()) {
            updated.add(selected.contains(part.localPosition())
                    ? part.withGeometry(part.localPosition(), part.facing(), stageIndex, part.rollDegrees())
                    : part);
        }
        return copyWithParts(blueprint, updated);
    }

    /** Sets a main-engine or RCS thrust cap for one component. */
    public static VehicleBlueprint setThrustLimit(final VehicleBlueprint blueprint,
            final BlueprintPosition position, final int percent) {
        if (percent < 0 || percent > 100) throw new IllegalArgumentException("Thrust limit must be between 0 and 100 percent.");
        return updateSettings(blueprint, position, part -> {
            final VehiclePartCategory category = VehiclePartCatalog.find(part.componentId())
                    .orElseThrow(() -> new IllegalArgumentException("Unknown component: " + part.componentId())).category();
            if (category != VehiclePartCategory.ENGINE && category != VehiclePartCategory.ATTITUDE_CONTROL) {
                throw new IllegalArgumentException("Thrust limit can only be set on engines and RCS thrusters.");
            }
            return part.withSettings(percent, part.fuelFillPercent(), part.separationDelayTicks());
        });
    }

    /** Sets the planned initial fill ratio for a fuel tank. */
    public static VehicleBlueprint setFuelFill(final VehicleBlueprint blueprint,
            final BlueprintPosition position, final int percent) {
        if (percent < 0 || percent > 100) throw new IllegalArgumentException("Fuel fill must be between 0 and 100 percent.");
        return updateSettings(blueprint, position, part -> {
            final VehiclePartCategory category = VehiclePartCatalog.find(part.componentId())
                    .orElseThrow(() -> new IllegalArgumentException("Unknown component: " + part.componentId())).category();
            if (category != VehiclePartCategory.FUEL_TANK) {
                throw new IllegalArgumentException("Fuel fill can only be set on fuel tanks.");
            }
            return part.withSettings(part.thrustLimitPercent(), percent, part.separationDelayTicks());
        });
    }

    /** Sets the staging delay for a decoupler, in game ticks (20 ticks = 1 second). */
    public static VehicleBlueprint setSeparationDelay(final VehicleBlueprint blueprint,
            final BlueprintPosition position, final int ticks) {
        if (ticks < 0 || ticks > 200) throw new IllegalArgumentException("Separation delay must be between 0 and 200 ticks.");
        return updateSettings(blueprint, position, part -> {
            final VehiclePartCategory category = VehiclePartCatalog.find(part.componentId())
                    .orElseThrow(() -> new IllegalArgumentException("Unknown component: " + part.componentId())).category();
            if (category != VehiclePartCategory.DECOUPLER) {
                throw new IllegalArgumentException("Separation delay can only be set on decouplers.");
            }
            return part.withSettings(part.thrustLimitPercent(), part.fuelFillPercent(), ticks);
        });
    }

    private static VehicleBlueprint updateSettings(final VehicleBlueprint blueprint,
            final BlueprintPosition position,
            final java.util.function.UnaryOperator<VehicleBlueprint.PartPlacement> change) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(position, "position");
        final int index = indexAt(blueprint.parts(), position);
        if (index < 0) throw new IllegalArgumentException("There is no component at " + position + ".");
        final List<VehicleBlueprint.PartPlacement> parts = new ArrayList<>(blueprint.parts());
        final VehicleBlueprint.PartPlacement updated = change.apply(parts.get(index));
        validatePlacementSettings(updated);
        parts.set(index, updated);
        return copyWithParts(blueprint, parts);
    }

    private static void validatePlacementSettings(final VehicleBlueprint.PartPlacement part) {
        final VehiclePartCategory category = VehiclePartCatalog.find(part.componentId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown component: " + part.componentId())).category();
        if (part.thrustLimitPercent() != 100
                && category != VehiclePartCategory.ENGINE && category != VehiclePartCategory.ATTITUDE_CONTROL) {
            throw new IllegalArgumentException("Thrust limit is only valid for engines and RCS thrusters.");
        }
        if (part.fuelFillPercent() != 100 && category != VehiclePartCategory.FUEL_TANK) {
            throw new IllegalArgumentException("Fuel fill is only valid for fuel tanks.");
        }
        if (part.separationDelayTicks() != 0 && category != VehiclePartCategory.DECOUPLER) {
            throw new IllegalArgumentException("Separation delay is only valid for decouplers.");
        }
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
