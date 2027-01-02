package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CelestialEnvironmentSimulationTest {
    @Test
    void terraHasAPlayableBreathableSurface() {
        var conditions = CelestialEnvironmentSimulation.conditionsAt("terra", 0.0D);
        assertEquals("BREATHABLE", conditions.classification());
        assertTrue(conditions.breathable());
        assertEquals(101.3D, conditions.pressureKpa(), 0.01D);
        assertEquals(1.0D, conditions.gravityG(), 0.001D);
    }

    @Test
    void lowOrbitAroundTerraIsOutsideThePlayableAtmosphere() {
        var orbit = CelestialEnvironmentSimulation.conditionsAt(
                "terra", OrbitalFlightSimulation.ORBIT_ALTITUDE);
        assertEquals("VACUUM", orbit.classification());
        assertFalse(orbit.breathable());
        assertTrue(orbit.pressureKpa() < 0.01D);
    }

    @Test
    void airPressureAndGravityDecreaseWithAltitude() {
        var surface = CelestialEnvironmentSimulation.conditionsAt("terra", 0.0D);
        var high = CelestialEnvironmentSimulation.conditionsAt("terra", 1_200.0D);
        assertTrue(high.pressureKpa() < surface.pressureKpa());
        assertTrue(high.gravityG() < surface.gravityG());
        assertEquals("VACUUM", high.classification());
    }

    @Test
    void vacuumBodiesDoNotGainAnAtmosphereAtSurface() {
        for (String body : new String[]{"mercury", "luna", "phobos", "deimos", "europa"}) {
            var conditions = CelestialEnvironmentSimulation.conditionsAt(body, 0.0D);
            assertEquals(0.0D, conditions.pressureKpa());
            assertEquals("VACUUM", conditions.classification());
        }
    }

    @Test
    void venusHasHighPressureAndTitanHasUnbreathableAtmosphere() {
        assertEquals("HIGH PRESSURE",
                CelestialEnvironmentSimulation.conditionsAt("venus", 0.0D).classification());
        var titan = CelestialEnvironmentSimulation.conditionsAt("titan", 0.0D);
        assertEquals("UNSAFE AIR", titan.classification());
        assertFalse(titan.breathable());
    }

    @Test
    void everyKnownBodyHasFiniteConditions() {
        for (CelestialSystem.Body body : CelestialSystem.BODIES) {
            var conditions = CelestialEnvironmentSimulation.conditionsAt(body.id(), 25.0D);
            assertTrue(Double.isFinite(conditions.gravityG()), body.id());
            assertTrue(Double.isFinite(conditions.temperatureC()), body.id());
            assertTrue(Double.isFinite(conditions.pressureKpa()), body.id());
        }
    }

    @Test
    void atmosphericDensityFallsWithAltitudeAndTracksSurfacePressure() {
        double terraSurface = CelestialEnvironmentSimulation.densityRatioAt("terra", 0.0D);
        double terraHigh = CelestialEnvironmentSimulation.densityRatioAt("terra", 300.0D);
        double venusSurface = CelestialEnvironmentSimulation.densityRatioAt("venus", 0.0D);

        assertEquals(1.0D, terraSurface, 1.0E-9D);
        assertTrue(terraHigh < terraSurface);
        assertTrue(venusSurface > terraSurface);
        assertEquals(0.0D, CelestialEnvironmentSimulation.densityRatioAt("luna", 0.0D));
    }

    @Test
    void invalidAltitudeIsClampedSafely() {
        var conditions = CelestialEnvironmentSimulation.conditionsAt("terra", Double.NaN);
        assertEquals(0.0D, conditions.altitude());
        assertTrue(conditions.pressureKpa() > 0.0D);
    }
}
