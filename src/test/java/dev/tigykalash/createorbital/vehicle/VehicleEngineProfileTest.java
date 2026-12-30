package dev.tigykalash.createorbital.vehicle;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VehicleEngineProfileTest {
    @Test
    void nativeOrbitalEngineLineHasIndependentProfiles() {
        assertEquals(6, VehiclePartCatalog.engineProfiles().size());
        assertTrue(VehiclePartCatalog.engineProfile(VehiclePartCatalog.ENGINE_LIQUID_SMALL).orElseThrow().thrustUnits()
                < VehiclePartCatalog.engineProfile(VehiclePartCatalog.ENGINE_LIQUID_HEAVY).orElseThrow().thrustUnits());
        assertEquals(VehicleEngineProfile.Propellant.SOLID,
                VehiclePartCatalog.engineProfile(VehiclePartCatalog.ENGINE_SOLID_BOOSTER).orElseThrow().propellant());
        assertTrue(VehiclePartCatalog.engineProfile(VehiclePartCatalog.ENGINE_VACUUM).orElseThrow().vacuumEfficiency() > 1.0d);
        assertEquals(VehicleEngineProfile.Role.ATTITUDE_CONTROL,
                VehiclePartCatalog.engineProfile(VehiclePartCatalog.ENGINE_RCS).orElseThrow().role());
    }

    @Test
    void engineProfileRejectsInvalidGameplayValues() {
        assertThrows(IllegalArgumentException.class, () -> new VehicleEngineProfile(
                VehiclePartCatalog.ENGINE, VehicleEngineProfile.Role.MAIN_ENGINE,
                VehicleEngineProfile.Propellant.LIQUID, 0, 1, 1.0d, false));
        assertThrows(IllegalArgumentException.class, () -> new VehicleEngineProfile(
                VehiclePartCatalog.ENGINE_RCS, VehicleEngineProfile.Role.ATTITUDE_CONTROL,
                VehicleEngineProfile.Propellant.MONOPROPELLANT, 1, 1, 1.0d, true));
    }
}
