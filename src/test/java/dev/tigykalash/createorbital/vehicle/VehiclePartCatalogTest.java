package dev.tigykalash.createorbital.vehicle;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VehiclePartCatalogTest {
    @Test
    void catalogContainsNativeAndExternalComponents() {
        assertTrue(VehiclePartCatalog.find(VehiclePartCatalog.COMMAND_MODULE).isPresent());
        assertTrue(VehiclePartCatalog.find(VehiclePartCatalog.CREATE_FLUID_TANK).isPresent());
        assertTrue(VehiclePartCatalog.find(VehiclePartCatalog.PROPULSION_THRUSTER).isPresent());
        assertTrue(VehiclePartCatalog.find(VehiclePartCatalog.PROPULSION_ION_THRUSTER).isPresent());
        assertTrue(VehiclePartCatalog.find(VehiclePartCatalog.PROPULSION_RCS_THRUSTER).isPresent());
    }

    @Test
    void externalTankCapacityIsMarkedAsDynamic() {
        assertTrue(VehiclePartCatalog.find(VehiclePartCatalog.CREATE_FLUID_TANK)
                .orElseThrow().hasDynamicFuelCapacity());
        assertTrue(VehiclePartCatalog.find(VehiclePartCatalog.PROPULSION_FLUID_TANK)
                .orElseThrow().hasDynamicFuelCapacity());
        assertEquals(640, VehiclePartCatalog.find(VehiclePartCatalog.FUEL_TANK)
                .orElseThrow().fuelCapacityUnits());
    }

    @Test
    void propulsionRcsIsAttitudeControlNotMainEngine() {
        assertEquals(VehiclePartCategory.ATTITUDE_CONTROL,
                VehiclePartCatalog.find(VehiclePartCatalog.PROPULSION_RCS_THRUSTER).orElseThrow().category());
    }

    @Test
    void commandAliasesResolveToFullExternalIds() {
        assertEquals(VehiclePartCatalog.CREATE_FLUID_TANK,
                VehiclePartCatalog.findByAlias("create_fluid_tank").orElseThrow().id());
        assertEquals(VehiclePartCatalog.PROPULSION_THRUSTER,
                VehiclePartCatalog.findByAlias("propulsion_thruster").orElseThrow().id());
        assertTrue(VehiclePartCatalog.findByAlias("not_a_part").isEmpty());
    }

    @Test
    void catalogOrderIsAlphabeticalByNamespacedId() {
        final List<String> sortedIds = VehiclePartCatalog.sortedDefinitions().stream()
                .map(definition -> definition.id().toString())
                .toList();
        assertEquals(sortedIds.stream().sorted().toList(), sortedIds);
    }
}
