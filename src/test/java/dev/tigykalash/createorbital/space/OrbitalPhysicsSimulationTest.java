package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrbitalPhysicsSimulationTest {
    @Test
    void localFlightUsesMetresWhileVoxelPlanetsKeepTheirBuildableVisualRadius() {
        assertEquals(6_371_000.0D, OrbitalPhysicsSimulation.referenceRadius("terra"));
        assertEquals(64.0D, OrbitalPhysicsSimulation.visualSurfaceRadius("terra"));
        assertEquals(69_911_000.0D, OrbitalPhysicsSimulation.referenceRadius("jupiter"));
        assertEquals(20.0D, OrbitalPhysicsSimulation.visualSurfaceRadius("jupiter"));
    }

    @Test
    void eachPlanetHasItsOwnLowOrbitAltitude() {
        assertEquals(160_000.0D, OrbitalPhysicsSimulation.minimumOrbitAltitude("terra"));
        assertEquals(30_000.0D, OrbitalPhysicsSimulation.minimumOrbitAltitude("luna"));
        assertEquals(250_000.0D, OrbitalPhysicsSimulation.minimumOrbitAltitude("venus"));
        assertEquals(120_000.0D, OrbitalPhysicsSimulation.minimumOrbitAltitude("mars"));
        assertEquals(1_000_000.0D, OrbitalPhysicsSimulation.minimumOrbitAltitude("jupiter"));
        assertEquals(1_000_000.0D, OrbitalPhysicsSimulation.minimumOrbitAltitude("saturn"));
        assertNotEquals(OrbitalPhysicsSimulation.minimumOrbitAltitude("terra"),
                OrbitalPhysicsSimulation.minimumOrbitAltitude("mars"));
    }

    @Test
    void surfaceAndOrbitVectorsAreExpandedToRealMetreRadii() {
        var surface = OrbitalPhysicsSimulation.physicalOrbitalPosition("terra",
                new OrbitalMechanicsSimulation.Vector3(0.0D, 64.0D, 0.0D));
        var lowOrbit = OrbitalPhysicsSimulation.physicalOrbitalPosition("terra",
                new OrbitalMechanicsSimulation.Vector3(0.0D, 160_064.0D, 0.0D));
        assertEquals(6_371_000.0D, surface.length(), 1.0E-6D);
        assertEquals(6_531_000.0D, lowOrbit.length(), 1.0E-6D);
    }

    @Test
    void circularOrbitSpeedUsesPhysicalRadiusAndBodyGravity() {
        double terraRadius = OrbitalPhysicsSimulation.referenceRadius("terra");
        double terraAltitude = OrbitalFlightSimulation.launchRequirements("terra").altitudeGain();
        double terraSpeed = OrbitalMechanicsSimulation.circularOrbitSpeed(
                OrbitalPhysicsSimulation.gravitationalParameter("terra"),
                terraRadius + terraAltitude);
        assertTrue(terraSpeed > 7_700.0D && terraSpeed < 7_900.0D);

        double marsRadius = OrbitalPhysicsSimulation.referenceRadius("mars");
        double marsAltitude = OrbitalFlightSimulation.launchRequirements("mars").altitudeGain();
        double marsSpeed = OrbitalMechanicsSimulation.circularOrbitSpeed(
                OrbitalPhysicsSimulation.gravitationalParameter("mars"),
                marsRadius + marsAltitude);
        assertTrue(marsSpeed > 3_000.0D && marsSpeed < 4_000.0D);
        assertTrue(marsSpeed < terraSpeed);
    }

    @Test
    void everyKnownBodyHasAValidPhysicalRadiusAndVisualRadius() {
        for (CelestialSystem.Body body : CelestialSystem.BODIES) {
            assertTrue(OrbitalPhysicsSimulation.referenceRadius(body.id()) > 0.0D, body.id());
            assertTrue(OrbitalPhysicsSimulation.visualSurfaceRadius(body.id()) > 0.0D, body.id());
            assertTrue(OrbitalPhysicsSimulation.minimumOrbitAltitude(body.id()) > 0.0D, body.id());
        }
    }
}
