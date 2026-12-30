package dev.tigykalash.createorbital.vehicle;

import dev.tigykalash.createorbital.vehicle.VehicleBlueprint.PartPlacement;
import dev.tigykalash.createorbital.vehicle.VehicleBlueprintValidator.Report;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class VehicleBlueprintValidatorTest {
    private static final ComponentId COMMAND_ID = ComponentId.parse("create_orbital:command_module");
    private static final ComponentId TANK_ID = ComponentId.parse("create_orbital:fuel_tank");
    private static final ComponentId ENGINE_ID = ComponentId.parse("create_orbital:engine");

    private static final Map<ComponentId, VehiclePartDefinition> CATALOG = Map.of(
            COMMAND_ID, new VehiclePartDefinition(COMMAND_ID, VehiclePartCategory.COMMAND_MODULE, 3.0d, 0),
            TANK_ID, new VehiclePartDefinition(TANK_ID, VehiclePartCategory.FUEL_TANK, 5.0d, 640),
            ENGINE_ID, new VehiclePartDefinition(ENGINE_ID, VehiclePartCategory.ENGINE, 4.0d, 0)
    );

    @Test
    void acceptsACompleteBlueprintAndCalculatesTotals() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(),
                "Starter",
                List.of(
                        new PartPlacement(COMMAND_ID, new BlueprintPosition(0, 0, 0), VehicleFacing.UP, 0),
                        new PartPlacement(TANK_ID, new BlueprintPosition(0, 1, 0), VehicleFacing.UP, 0),
                        new PartPlacement(ENGINE_ID, new BlueprintPosition(0, -1, 0), VehicleFacing.DOWN, 0)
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
    void recognizesCreateTankAndPropulsionThrusterAsExternalParts() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(),
                "Create fuel rocket",
                List.of(
                        new PartPlacement(VehiclePartCatalog.COMMAND_MODULE, new BlueprintPosition(0, 0, 0), VehicleFacing.UP, 0),
                        new PartPlacement(VehiclePartCatalog.CREATE_FLUID_TANK, new BlueprintPosition(0, 1, 0), VehicleFacing.UP, 0),
                        new PartPlacement(VehiclePartCatalog.PROPULSION_THRUSTER, new BlueprintPosition(0, -1, 0), VehicleFacing.DOWN, 0),
                        new PartPlacement(VehiclePartCatalog.PROPULSION_RCS_THRUSTER, new BlueprintPosition(1, 0, 0), VehicleFacing.EAST, 0)
                )
        );

        final Report report = VehicleBlueprintValidator.validate(blueprint, VehiclePartCatalog.definitions());

        assertTrue(report.valid(), report.errors().toString());
        assertEquals(0L, report.fuelCapacityUnits(),
                "External tank capacity is read dynamically after the rocket is assembled.");
    }

    @Test
    void reportsMissingEngine() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(),
                "No engine",
                List.of(
                        new PartPlacement(COMMAND_ID, new BlueprintPosition(0, 0, 0), VehicleFacing.UP, 0),
                        new PartPlacement(TANK_ID, new BlueprintPosition(0, 1, 0), VehicleFacing.UP, 0)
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
                List.of(
                        new PartPlacement(COMMAND_ID, new BlueprintPosition(0, 0, 0), VehicleFacing.UP, 0),
                        new PartPlacement(TANK_ID, new BlueprintPosition(0, 0, 0), VehicleFacing.UP, 0),
                        new PartPlacement(ENGINE_ID, new BlueprintPosition(0, -1, 0), VehicleFacing.DOWN, 0)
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
                List.of(
                        new PartPlacement(COMMAND_ID, new BlueprintPosition(0, 0, 0), VehicleFacing.UP, 0),
                        new PartPlacement(ENGINE_ID, new BlueprintPosition(0, -1, 0), VehicleFacing.DOWN, 2)
                )
        );

        final Report report = VehicleBlueprintValidator.validate(blueprint, CATALOG);

        assertFalse(report.valid());
        assertTrue(report.errors().contains("Stage indices must be consecutive and start at 0."));
        assertEquals(3, report.stageCount());
    }


    @Test
    void rejectsCommandModuleOutsideFirstStage() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(), "Late command module",
                List.of(
                        new PartPlacement(COMMAND_ID, new BlueprintPosition(0, 0, 0), VehicleFacing.UP, 1),
                        new PartPlacement(ENGINE_ID, new BlueprintPosition(0, -1, 0), VehicleFacing.DOWN, 0)
                )
        );
        final Report report = VehicleBlueprintValidator.validate(blueprint, CATALOG);
        assertFalse(report.valid());
        assertTrue(report.errors().contains("The command module must belong to stage 0."));
    }

    @Test
    void rejectsMultipleCommandModules() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(), "Two command modules",
                List.of(
                        new PartPlacement(COMMAND_ID, new BlueprintPosition(0, 0, 0), VehicleFacing.UP, 0),
                        new PartPlacement(COMMAND_ID, new BlueprintPosition(1, 0, 0), VehicleFacing.UP, 0),
                        new PartPlacement(ENGINE_ID, new BlueprintPosition(0, -1, 0), VehicleFacing.DOWN, 0)
                )
        );
        final Report report = VehicleBlueprintValidator.validate(blueprint, CATALOG);
        assertFalse(report.valid());
        assertTrue(report.errors().contains("A blueprint can contain only one command module."));
    }

    @Test
    void fuelCapacityIsAllowedOnlyOnFuelTanks() {
        assertThrows(IllegalArgumentException.class, () ->
                new VehiclePartDefinition(
                        ComponentId.parse("create_orbital:bad_engine"),
                        VehiclePartCategory.ENGINE,
                        1.0d,
                        10
                )
        );
    }

    @Test
    void rejectsMalformedComponentIds() {
        assertThrows(IllegalArgumentException.class, () -> ComponentId.parse("not-a-namespaced-id"));
    }
}
