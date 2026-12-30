package dev.tigykalash.createorbital.vehicle;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Produces an informational, per-stage breakdown of a rocket blueprint.
 * It deliberately does not enforce physical attachment or staging rules.
 */
public final class VehicleBlueprintStageAnalyzer {
    private VehicleBlueprintStageAnalyzer() {
    }

    public static List<StageSummary> analyze(
            final VehicleBlueprint blueprint,
            final Map<ComponentId, VehiclePartDefinition> catalog
    ) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(catalog, "catalog");

        final Map<Integer, MutableStage> stages = new TreeMap<>();
        for (final VehicleBlueprint.PartPlacement placement : blueprint.parts()) {
            final MutableStage stage = stages.computeIfAbsent(
                    placement.stageIndex(), ignored -> new MutableStage());
            stage.partCount++;

            final VehiclePartDefinition definition = catalog.get(placement.componentId());
            if (definition == null) {
                stage.unknownPartCount++;
                continue;
            }

            stage.dryMassUnits += definition.dryMassUnits();
            switch (definition.category()) {
                case ENGINE -> stage.engineCount++;
                case FUEL_TANK -> {
                    stage.tankCount++;
                    stage.fuelCapacityUnits += definition.fuelCapacityUnits();
                    stage.hasDynamicTank |= definition.hasDynamicFuelCapacity();
                }
                case DECOUPLER -> stage.decouplerCount++;
                default -> {
                    // Other categories contribute mass and part count only.
                }
            }
        }

        final List<StageSummary> result = new ArrayList<>(stages.size());
        for (final Map.Entry<Integer, MutableStage> entry : stages.entrySet()) {
            final MutableStage stage = entry.getValue();
            result.add(new StageSummary(
                    entry.getKey(),
                    stage.partCount,
                    stage.engineCount,
                    stage.tankCount,
                    stage.decouplerCount,
                    stage.unknownPartCount,
                    stage.dryMassUnits,
                    stage.fuelCapacityUnits,
                    stage.hasDynamicTank
            ));
        }
        return List.copyOf(result);
    }

    public record StageSummary(
            int stageIndex,
            int partCount,
            int engineCount,
            int tankCount,
            int decouplerCount,
            int unknownPartCount,
            double dryMassUnits,
            long fuelCapacityUnits,
            boolean hasDynamicTank
    ) {
    }

    private static final class MutableStage {
        private int partCount;
        private int engineCount;
        private int tankCount;
        private int decouplerCount;
        private int unknownPartCount;
        private double dryMassUnits;
        private long fuelCapacityUnits;
        private boolean hasDynamicTank;
    }
}
