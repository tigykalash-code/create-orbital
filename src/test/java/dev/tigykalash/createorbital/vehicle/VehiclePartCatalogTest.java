package dev.tigykalash.createorbital.vehicle;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VehiclePartCatalogTest {
    @Test
    void starterCatalogContainsCoreRocketParts() {
        assertEquals(7, VehiclePartCatalog.definitions().size());
        assertEquals(VehiclePartCategory.COMMAND_MODULE,
                VehiclePartCatalog.find(VehiclePartCatalog.COMMAND_MODULE).orElseThrow().category());
        assertEquals(VehiclePartCategory.FUEL_TANK,
                VehiclePartCatalog.find(VehiclePartCatalog.FUEL_TANK).orElseThrow().category());
        assertEquals(VehiclePartCategory.ENGINE,
                VehiclePartCatalog.find(VehiclePartCatalog.ENGINE).orElseThrow().category());
    }

    @Test
    void onlyFuelTankProvidesFuelCapacity() {
        for (final VehiclePartDefinition definition : VehiclePartCatalog.definitions().values()) {
            if (definition.category() == VehiclePartCategory.FUEL_TANK) {
                assertTrue(definition.fuelCapacityUnits() > 0);
            } else {
                assertEquals(0, definition.fuelCapacityUnits());
            }
        }
    }

    @Test
    void catalogOrderIsAlphabeticalByNamespacedId() {
        final List<String> sortedIds = VehiclePartCatalog.sortedDefinitions().stream()
                .map(definition -> definition.id().toString())
                .toList();
        assertEquals(sortedIds.stream().sorted().toList(), sortedIds);
    }
}
