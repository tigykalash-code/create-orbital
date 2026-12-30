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
        assertEquals(1, stages.get(0).tankCount());
        assertEquals(640L, stages.get(0).fuelCapacityUnits());
        assertFalse(stages.get(0).hasDynamicTank());

        assertEquals(1, stages.get(1).stageIndex());
        assertEquals(3, stages.get(1).partCount());
        assertEquals(1, stages.get(1).engineCount());
        assertEquals(1, stages.get(1).tankCount());
        assertEquals(1, stages.get(1).decouplerCount());
        assertTrue(stages.get(1).hasDynamicTank());
        assertEquals(0L, stages.get(1).fuelCapacityUnits());
    }

    @Test
    void returnsNoStagesForAnEmptyBlueprint() {
        final VehicleBlueprint blueprint =
                new VehicleBlueprint(UUID.randomUUID(), "Empty", List.of());

        assertTrue(VehicleBlueprintStageAnalyzer.analyze(
                blueprint, VehiclePartCatalog.definitions()).isEmpty());
    }
}
