package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SatelliteDeploymentSimulationTest {
    @Test
    void satellitesCanOnlyBeDeployedFromAnOrbit() {
        assertFalse(SatelliteDeploymentSimulation.canDeploy(OrbitalFlightSimulation.Phase.SURFACE));
        assertFalse(SatelliteDeploymentSimulation.canDeploy(OrbitalFlightSimulation.Phase.ASCENT));
        assertTrue(SatelliteDeploymentSimulation.canDeploy(OrbitalFlightSimulation.Phase.LOW_ORBIT));
        assertTrue(SatelliteDeploymentSimulation.canDeploy(OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT));
        assertFalse(SatelliteDeploymentSimulation.canDeploy(OrbitalFlightSimulation.Phase.TRANSFER));
        assertFalse(SatelliteDeploymentSimulation.canDeploy(OrbitalFlightSimulation.Phase.DESCENT));
    }

    @Test
    void satelliteSlotsAreDeterministicAndOutsideTheShipOrbit() {
        var body = CelestialSystem.findBody("terra").orElseThrow();
        var first = SatelliteDeploymentSimulation.slotFor("terra", 100.0D, 96.0D, -100.0D, 0);
        var second = SatelliteDeploymentSimulation.slotFor("terra", 100.0D, 96.0D, -100.0D, 1);
        var repeat = SatelliteDeploymentSimulation.slotFor("terra", 100.0D, 96.0D, -100.0D, 0);

        assertTrue(first.isFinite());
        assertEquals(first, repeat);
        assertNotEquals(first, second);
        assertEquals(SatelliteDeploymentSimulation.orbitRadius(body), first.radius(), 1.0E-9D);
        assertTrue(first.radius() > PlanetVisualScale.radiusFor("terra", body.physicalRadius())
                + OrbitalFlightSimulation.ORBIT_ALTITUDE);
    }

    @Test
    void gasGiantsCanHostOrbitalSatellitesEvenWithoutLandingSurfaces() {
        var jupiter = SatelliteDeploymentSimulation.slotFor("jupiter", 0.0D, 96.0D, 0.0D, 0);
        assertTrue(jupiter.isFinite());
        assertTrue(jupiter.radius() > 0.0D);
    }

    @Test
    void deployedSatellitesExtendPlanetaryScannerRelayRange() {
        assertEquals(16.0D, SatelliteDeploymentSimulation.surveyRangeForRelayCount(0));
        assertEquals(64.0D, SatelliteDeploymentSimulation.surveyRangeForRelayCount(1));
        assertEquals(64.0D, SatelliteDeploymentSimulation.surveyRangeForRelayCount(3));
        assertEquals(96.0D, SatelliteDeploymentSimulation.surveyRangeForRelayCount(4));
        assertEquals(96.0D, SatelliteDeploymentSimulation.surveyRangeForRelayCount(100));
        assertEquals(16.0D, SatelliteDeploymentSimulation.surveyRangeForRelayCount(-5));
    }

    @Test
    void starAndUnknownBodiesCannotHaveSatelliteSlots() {
        assertEquals(0.0D, SatelliteDeploymentSimulation.slotFor(
                "sol", 0.0D, 96.0D, 0.0D, 0).radius());
        assertEquals(0.0D, SatelliteDeploymentSimulation.slotFor(
                "unknown", 0.0D, 96.0D, 0.0D, 0).radius());
    }
}
