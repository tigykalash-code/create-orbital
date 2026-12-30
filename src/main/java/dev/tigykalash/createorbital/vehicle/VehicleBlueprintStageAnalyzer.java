package dev.tigykalash.createorbital.vehicle;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Produces a design-time breakdown of each rocket stage.
 * Native engine estimates use Orbital gameplay profiles; external engines and
 * dynamic fluid tanks stay explicitly unknown until their live integrations
 * provide verified data. This class does not simulate flight or staging.
 */
public final class VehicleBlueprintStageAnalyzer {
    private VehicleBlueprintStageAnalyzer() {
    }

    public static List<StageSummary> analyze(
            final VehicleBlueprint blueprint,
            final Map<ComponentId, VehiclePartDefinition> catalog
    ) {
        Objects.requireNonNull(blueprint, "blueprint");
        return analyze(blueprint.parts(), catalog);
    }

    public static List<StageSummary> analyze(
            final List<VehicleBlueprint.PartPlacement> placements,
            final Map<ComponentId, VehiclePartDefinition> catalog
    ) {
        Objects.requireNonNull(placements, "placements");
        Objects.requireNonNull(catalog, "catalog");
        final Map<Integer, MutableStage> stages = new TreeMap<>();

        for (final VehicleBlueprint.PartPlacement placement : placements) {
            Objects.requireNonNull(placement, "placement");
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
                case ENGINE -> {
                    stage.engineCount++;
                    final VehicleEngineProfile profile = VehiclePartCatalog
                            .engineProfile(placement.componentId()).orElse(null);
                    if (profile == null || profile.role() != VehicleEngineProfile.Role.MAIN_ENGINE) {
                        stage.enginesWithoutProfileCount++;
                    } else {
                        stage.profiledEngineCount++;
                        stage.ratedThrustUnits += profile.thrustUnits();
                        stage.configuredThrustUnits += profile.thrustUnits()
                                * placement.thrustLimitPercent() / 100.0d;
                        stage.configuredConsumptionUnitsPerTick += profile.consumptionUnitsPerTick()
                                * placement.thrustLimitPercent() / 100.0d;
                    }
                }
                case FUEL_TANK -> {
                    stage.tankCount++;
                    if (definition.hasDynamicFuelCapacity()) {
                        stage.dynamicTankCount++;
                        stage.hasDynamicTank = true;
                    } else {
                        stage.fuelCapacityUnits += definition.fuelCapacityUnits();
                        stage.plannedFuelUnits += Math.round(
                                definition.fuelCapacityUnits() * placement.fuelFillPercent() / 100.0d);
                    }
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
                    entry.getKey(), stage.partCount, stage.engineCount, stage.tankCount,
                    stage.decouplerCount, stage.unknownPartCount, stage.dryMassUnits,
                    stage.fuelCapacityUnits, stage.hasDynamicTank, stage.profiledEngineCount,
                    stage.enginesWithoutProfileCount, stage.ratedThrustUnits,
                    stage.configuredThrustUnits, stage.configuredConsumptionUnitsPerTick,
                    stage.dynamicTankCount, stage.plannedFuelUnits));
        }
        return List.copyOf(result);
    }

    public record StageSummary(
            int stageIndex, int partCount, int engineCount, int tankCount,
            int decouplerCount, int unknownPartCount, double dryMassUnits,
            long fuelCapacityUnits, boolean hasDynamicTank, int profiledEngineCount,
            int enginesWithoutProfileCount, double ratedThrustUnits,
            double configuredThrustUnits, double configuredConsumptionUnitsPerTick,
            int dynamicTankCount, long plannedFuelUnits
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
        private int profiledEngineCount;
        private int enginesWithoutProfileCount;
        private double ratedThrustUnits;
        private double configuredThrustUnits;
        private double configuredConsumptionUnitsPerTick;
        private int dynamicTankCount;
        private long plannedFuelUnits;
    }
}
