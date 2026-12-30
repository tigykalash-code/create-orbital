package dev.tigykalash.createorbital.vehicle;

import dev.tigykalash.createorbital.vehicle.VehicleBlueprint.PartPlacement;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class VehicleBlueprintStageAnalyzerTest {
    @Test
    void summarizesPartsIndependentlyForEachStageInOrder() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(),
                "Two stage test",
                List.of(
                        new PartPlacement(VehiclePartCatalog.COMMAND_MODULE,
                                new BlueprintPosition(0, 2, 0), VehicleFacing.UP, 0),
                        new PartPlacement(VehiclePartCatalog.FUEL_TANK,
                                new BlueprintPosition(0, 1, 0), VehicleFacing.UP, 0),
                        new PartPlacement(VehiclePartCatalog.ENGINE,
                                new BlueprintPosition(0, 0, 0), VehicleFacing.DOWN, 0),
                        new PartPlacement(VehiclePartCatalog.DECOUPLER,
                                new BlueprintPosition(0, -1, 0), VehicleFacing.DOWN, 1),
                        new PartPlacement(VehiclePartCatalog.PROPULSION_THRUSTER,
                                new BlueprintPosition(0, -2, 0), VehicleFacing.DOWN, 1),
                        new PartPlacement(VehiclePartCatalog.PROPULSION_FLUID_TANK,
                                new BlueprintPosition(0, -3, 0), VehicleFacing.UP, 1)
                )
        );

        final List<VehicleBlueprintStageAnalyzer.StageSummary> stages =
                VehicleBlueprintStageAnalyzer.analyze(blueprint, VehiclePartCatalog.definitions());

        assertEquals(2, stages.size());
        assertEquals(0, stages.get(0).stageIndex());
        assertEquals(3, stages.get(0).partCount());
        assertEquals(1, stages.get(0).engineCount());
        assertEquals(1, stages.get(0).enginesWithoutProfileCount());
        assertEquals(0, stages.get(0).profiledEngineCount());
        assertEquals(1, stages.get(0).tankCount());
        assertEquals(640L, stages.get(0).fuelCapacityUnits());
        assertEquals(640L, stages.get(0).plannedFuelUnits());
        assertEquals(0, stages.get(0).dynamicTankCount());
        assertFalse(stages.get(0).hasDynamicTank());

        assertEquals(1, stages.get(1).stageIndex());
        assertEquals(3, stages.get(1).partCount());
        assertEquals(1, stages.get(1).engineCount());
        assertEquals(1, stages.get(1).enginesWithoutProfileCount());
        assertEquals(1, stages.get(1).tankCount());
        assertEquals(1, stages.get(1).decouplerCount());
        assertTrue(stages.get(1).hasDynamicTank());
        assertEquals(1, stages.get(1).dynamicTankCount());
        assertEquals(0L, stages.get(1).fuelCapacityUnits());
        assertEquals(0L, stages.get(1).plannedFuelUnits());
    }

    @Test
    void estimatesNativeEngineThrustAtConfiguredLimitAndInitialTankFuel() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(),
                "Configured stage",
                List.of(
                        new PartPlacement(VehiclePartCatalog.COMMAND_MODULE,
                                new BlueprintPosition(0, 2, 0), VehicleFacing.UP, 0),
                        new PartPlacement(VehiclePartCatalog.ENGINE_LIQUID_SMALL,
                                new BlueprintPosition(0, 0, 0), VehicleFacing.DOWN, 0,
                                0, 50, 100, 0),
                        new PartPlacement(VehiclePartCatalog.FUEL_TANK,
                                new BlueprintPosition(0, 1, 0), VehicleFacing.UP, 0,
                                0, 100, 25, 0),
                        new PartPlacement(VehiclePartCatalog.DECOUPLER,
                                new BlueprintPosition(0, -1, 0), VehicleFacing.DOWN, 1,
                                0, 100, 100, 35)
                )
        );

        final List<VehicleBlueprintStageAnalyzer.StageSummary> stages =
                VehicleBlueprintStageAnalyzer.analyze(blueprint, VehiclePartCatalog.definitions());

        assertEquals(2, stages.size());
        final var first = stages.get(0);
        assertEquals(1, first.profiledEngineCount());
        assertEquals(0, first.enginesWithoutProfileCount());
        assertEquals(120.0d, first.ratedThrustUnits(), 0.0001d);
        assertEquals(60.0d, first.configuredThrustUnits(), 0.0001d);
        assertEquals(1.5d, first.configuredConsumptionUnitsPerTick(), 0.0001d);
        assertEquals(640L, first.fuelCapacityUnits());
        assertEquals(160L, first.plannedFuelUnits());

        final var second = stages.get(1);
        assertEquals(1, second.decouplerCount());
        assertEquals(0, second.engineCount());
    }

    @Test
    void returnsNoStagesForAnEmptyBlueprint() {
        final VehicleBlueprint blueprint =
                new VehicleBlueprint(UUID.randomUUID(), "Empty", List.of());

        assertTrue(VehicleBlueprintStageAnalyzer.analyze(
                blueprint, VehiclePartCatalog.definitions()).isEmpty());
    }
}
