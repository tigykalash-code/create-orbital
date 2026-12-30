package dev.tigykalash.createorbital.vehicle;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Performs design-time checks before a blueprint is handed to the physical
 * assembly layer.
 */
public final class VehicleBlueprintValidator {
    private VehicleBlueprintValidator() {
    }

    public static Report validate(
            final VehicleBlueprint blueprint,
            final Map<ComponentId, VehiclePartDefinition> catalog
    ) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(catalog, "catalog");

        final List<String> errors = new ArrayList<>();
        final Set<BlueprintPosition> occupiedPositions = new HashSet<>();
        final TreeSet<Integer> stageIndices = new TreeSet<>();

        double dryMassUnits = 0.0d;
        long fuelCapacityUnits = 0L;
        int commandModuleCount = 0;
        boolean hasEngine = false;

        if (blueprint.parts().isEmpty()) {
            errors.add("The blueprint contains no components.");
        }

        for (final VehicleBlueprint.PartPlacement placement : blueprint.parts()) {
            if (!occupiedPositions.add(placement.localPosition())) {
                errors.add("More than one component occupies " + placement.localPosition() + ".");
            }

            stageIndices.add(placement.stageIndex());

            final VehiclePartDefinition definition = catalog.get(placement.componentId());
            if (definition == null) {
                errors.add("Unknown component: " + placement.componentId() + ".");
                continue;
            }

            dryMassUnits += definition.dryMassUnits();
            fuelCapacityUnits += definition.fuelCapacityUnits();
            if (definition.category() == VehiclePartCategory.COMMAND_MODULE) {
                commandModuleCount++;
                if (placement.stageIndex() != 0) {
                    errors.add("The command module must belong to stage 0.");
                }
            }
            hasEngine |= definition.category() == VehiclePartCategory.ENGINE;
        }

        if (commandModuleCount == 0) {
            errors.add("A command module is required.");
        } else if (commandModuleCount > 1) {
            errors.add("A blueprint can contain only one command module.");
        }
        if (!hasEngine) {
            errors.add("At least one engine is required.");
        }

        int expectedStage = 0;
        for (final int stageIndex : stageIndices) {
            if (stageIndex != expectedStage) {
                errors.add("Stage indices must be consecutive and start at 0.");
                break;
            }
            expectedStage++;
        }

        if (!Double.isFinite(dryMassUnits)) {
            errors.add("The total dry mass exceeds the supported game-value range.");
        }

        final int stageCount = stageIndices.isEmpty() ? 0 : stageIndices.last() + 1;
        return new Report(
                errors.isEmpty(),
                errors,
                dryMassUnits,
                fuelCapacityUnits,
                stageCount,
                blueprint.parts().size()
        );
    }

    public record Report(
            boolean valid,
            List<String> errors,
            double dryMassUnits,
            long fuelCapacityUnits,
            int stageCount,
            int partCount
    ) {
        public Report {
            errors = List.copyOf(errors);
        }
    }
}
