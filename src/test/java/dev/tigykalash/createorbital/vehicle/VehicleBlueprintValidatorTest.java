package dev.tigykalash.createorbital.vehicle;

import dev.tigykalash.createorbital.vehicle.VehicleBlueprint.PartPlacement;
import dev.tigykalash.createorbital.vehicle.VehicleBlueprintValidator.Report;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class VehicleBlueprintValidatorTest {
    private static final ResourceLocation COMMAND_ID = ResourceLocation.parse("create_orbital:command_module");
    private static final ResourceLocation TANK_ID = ResourceLocation.parse("create_orbital:fuel_tank");
    private static final ResourceLocation ENGINE_ID = ResourceLocation.parse("create_orbital:engine");

    private static final Map<ResourceLocation, VehiclePartDefinition> CATALOG = Map.of(
            COMMAND_ID, new VehiclePartDefinition(COMMAND_ID, VehiclePartCategory.COMMAND_MODULE, 3.0d, 0),
            TANK_ID, new VehiclePartDefinition(TANK_ID, VehiclePartCategory.FUEL_TANK, 5.0d, 640),
            ENGINE_ID, new VehiclePartDefinition(ENGINE_ID, VehiclePartCategory.ENGINE, 4.0d, 0)
    );

    @Test
    void acceptsACompleteBlueprintAndCalculatesTotals() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(),
                "Starter",
                java.util.List.of(
                        new PartPlacement(COMMAND_ID, new BlockPos(0, 0, 0), Direction.UP, 0),
                        new PartPlacement(TANK_ID, new BlockPos(0, 1, 0), Direction.UP, 0),
                        new PartPlacement(ENGINE_ID, new BlockPos(0, -1, 0), Direction.DOWN, 0)
                )
        );

        final Report report = VehicleBlueprintValidator.validate(blueprint, CATALOG);

        assertTrue(report.valid(), report.errors().toString());
        assertEquals(12.0d, report.dryMassUnits(), 0.0001d);
        assertEquals(640L, report.fuelCapacityUnits());
        assertEquals(1, report.stageCount());
        assertEquals(3, report.partCount());
    }

    @Test
    void reportsMissingEngine() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(),
                "No engine",
                java.util.List.of(
                        new PartPlacement(COMMAND_ID, new BlockPos(0, 0, 0), Direction.UP, 0),
                        new PartPlacement(TANK_ID, new BlockPos(0, 1, 0), Direction.UP, 0)
                )
        );

        final Report report = VehicleBlueprintValidator.validate(blueprint, CATALOG);

        assertFalse(report.valid());
        assertTrue(report.errors().contains("At least one engine is required."));
    }

    @Test
    void reportsOverlappingComponents() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(),
                "Overlapping",
                java.util.List.of(
                        new PartPlacement(COMMAND_ID, new BlockPos(0, 0, 0), Direction.UP, 0),
                        new PartPlacement(TANK_ID, new BlockPos(0, 0, 0), Direction.UP, 0),
                        new PartPlacement(ENGINE_ID, new BlockPos(0, -1, 0), Direction.DOWN, 0)
                )
        );

        final Report report = VehicleBlueprintValidator.validate(blueprint, CATALOG);

        assertFalse(report.valid());
        assertTrue(report.errors().stream().anyMatch(error -> error.startsWith("More than one component")));
    }

    @Test
    void reportsGapsInStageNumbering() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(),
                "Stage gap",
                java.util.List.of(
                        new PartPlacement(COMMAND_ID, new BlockPos(0, 0, 0), Direction.UP, 0),
                        new PartPlacement(ENGINE_ID, new BlockPos(0, -1, 0), Direction.DOWN, 2)
                )
        );

        final Report report = VehicleBlueprintValidator.validate(blueprint, CATALOG);

        assertFalse(report.valid());
        assertTrue(report.errors().contains("Stage indices must be consecutive and start at 0."));
        assertEquals(3, report.stageCount());
    }

    @Test
    void fuelCapacityIsAllowedOnlyOnFuelTanks() {
        assertThrows(IllegalArgumentException.class, () ->
                new VehiclePartDefinition(
                        ResourceLocation.parse("create_orbital:bad_engine"),
                        VehiclePartCategory.ENGINE,
                        1.0d,
                        10
                )
        );
    }
}
